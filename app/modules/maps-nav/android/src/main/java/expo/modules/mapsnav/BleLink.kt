package expo.modules.mapsnav

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import java.util.UUID

enum class LinkState { DISCONNECTED, SCANNING, CONNECTING, CONNECTED }

data class DiscoveredDevice(val address: String, val name: String?, val rssi: Int)

class BleLink(context: Context, private val log: NavLog) {
  interface Listener {
    fun onStateChanged(state: LinkState, deviceName: String?)
    fun onDeviceFound(device: DiscoveredDevice)
    fun onConnected()
    fun onDisconnected()
    fun onError(message: String)
  }

  private val appContext = context.applicationContext
  private val handler = Handler(Looper.getMainLooper())
  private val lock = Any()
  private val adapter: BluetoothAdapter? =
    (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
  private val writeQueue = ArrayDeque<ByteArray>()

  private var gatt: BluetoothGatt? = null
  private var navCharacteristic: BluetoothGattCharacteristic? = null
  private var deviceAddress: String? = null
  private var writing = false
  private var scanning = false
  private var reconnectAttempts = 0
  private var discoveryAttempts = 0
  private var shouldReconnect = false
  private var reconnectRunnable: Runnable? = null

  var listener: Listener? = null

  var mtu: Int = DEFAULT_MTU
    private set

  var state: LinkState = LinkState.DISCONNECTED
    private set

  fun startScan() {
    if (state == LinkState.CONNECTED) return
    val adapter = adapter ?: return fail("Bluetooth is not available")
    if (!hasPermissions()) return fail("Bluetooth permissions are not granted")
    if (!adapter.isEnabled) return fail("Bluetooth is turned off")
    if (scanning) return

    val scanner = adapter.bluetoothLeScanner ?: return fail("Bluetooth LE scanner unavailable")
    val filter = ScanFilter.Builder()
      .setServiceUuid(ParcelUuid(UUID.fromString(Protocol.SERVICE_UUID)))
      .build()
    val settings = ScanSettings.Builder()
      .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
      .build()
    scanner.startScan(listOf(filter), settings, scanCallback)
    scanning = true
    setState(LinkState.SCANNING, null)
  }

  fun stopScan() {
    if (!scanning) return
    runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
    scanning = false
    if (state == LinkState.SCANNING) setState(LinkState.DISCONNECTED, null)
  }

  fun connect(address: String) {
    cancelReconnect()
    deviceAddress = address
    shouldReconnect = true
    connectNow()
  }

  val isReconnecting: Boolean
    get() = reconnectRunnable != null

  private fun connectNow() {
    if (!hasPermissions()) return failAndRetry("Bluetooth permissions are not granted")
    val adapter = adapter ?: return failAndRetry("Bluetooth is not available")
    if (!adapter.isEnabled) return failAndRetry("Bluetooth is turned off")

    val address = deviceAddress ?: return fail("No display selected")
    stopScan()
    closeGatt()
    discoveryAttempts = 0
    setState(LinkState.CONNECTING, null)

    val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull()
    if (device == null) {
      fail("Unknown device $address")
      return
    }

    val connection = runCatching {
      device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }.getOrNull()
    if (connection == null) {
      failAndRetry("Could not start a connection")
      return
    }
    gatt = connection
  }

  fun disconnect() {
    shouldReconnect = false
    cancelReconnect()
    stopScan()
    closeGatt()
    clearWriteQueue()
    setState(LinkState.DISCONNECTED, null)
  }

  fun write(frame: ByteArray) {
    synchronized(lock) { writeQueue.addLast(frame) }
    pump()
  }

  fun hasPermissions(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val scan = appContext.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)
    val connect = appContext.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
    return scan == PackageManager.PERMISSION_GRANTED && connect == PackageManager.PERMISSION_GRANTED
  }

  fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

  private fun pump() {
    val frame = synchronized(lock) {
      if (writing) return
      val next = writeQueue.removeFirstOrNull() ?: return
      writing = true
      next
    }

    val connection = gatt
    val characteristic = navCharacteristic
    if (connection == null || characteristic == null) {
      synchronized(lock) { writing = false }
      return
    }

    if (!writeFrame(connection, characteristic, frame)) {
      synchronized(lock) { writeQueue.addFirst(frame) }
      handler.postDelayed({
        synchronized(lock) { writing = false }
        pump()
      }, RETRY_DELAY_MS)
      return
    }

    handler.postDelayed({
      val stillWriting = synchronized(lock) { writing }
      if (stillWriting) {
        synchronized(lock) { writing = false }
        pump()
      }
    }, WRITE_TIMEOUT_MS)
  }

  @Suppress("DEPRECATION")
  private fun writeFrame(
    connection: BluetoothGatt,
    characteristic: BluetoothGattCharacteristic,
    frame: ByteArray
  ): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    connection.writeCharacteristic(characteristic, frame, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) ==
      BluetoothStatusCodes.SUCCESS
  } else {
    characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
    characteristic.value = frame
    connection.writeCharacteristic(characteristic)
  }

  private val scanCallback = object : ScanCallback() {
    override fun onScanResult(callbackType: Int, result: android.bluetooth.le.ScanResult) {
      val device = result.device ?: return
      val name = runCatching { device.name }.getOrNull()
      listener?.onDeviceFound(DiscoveredDevice(device.address, name, result.rssi))
    }

    override fun onScanFailed(errorCode: Int) {
      scanning = false
      log.error(TAG, "scan failed with code $errorCode")
    }
  }

  private val gattCallback = object : BluetoothGattCallback() {
    override fun onConnectionStateChange(connection: BluetoothGatt, status: Int, newState: Int) {
      when (newState) {
        BluetoothProfile.STATE_CONNECTED -> {
          log.info(TAG, "connected to ${connection.device.address}")
          discoveryAttempts = 0
          connection.requestMtu(Protocol.PREFERRED_MTU)
          connection.discoverServices()
        }
        BluetoothProfile.STATE_DISCONNECTED -> handleDisconnected(connection, status)
      }
    }

    override fun onMtuChanged(connection: BluetoothGatt, newMtu: Int, status: Int) {
      mtu = newMtu
      log.info(TAG, "MTU $newMtu (status $status)")
    }

    override fun onCharacteristicWrite(
      connection: BluetoothGatt,
      characteristic: BluetoothGattCharacteristic,
      status: Int
    ) {
      synchronized(lock) { writing = false }
      pump()
    }

    override fun onServicesDiscovered(connection: BluetoothGatt, status: Int) {
      if (status != BluetoothGatt.GATT_SUCCESS) {
        log.warn(TAG, "service discovery failed with status $status")
        retryDiscovery(connection)
        return
      }

      val characteristic = connection
        .getService(UUID.fromString(Protocol.SERVICE_UUID))
        ?.getCharacteristic(UUID.fromString(Protocol.NAV_CHARACTERISTIC_UUID))
      if (characteristic == null) {
        retryDiscovery(connection)
        return
      }

      navCharacteristic = characteristic
      reconnectAttempts = 0
      discoveryAttempts = 0
      setState(LinkState.CONNECTED, connection.device.name)
      listener?.onConnected()
    }
  }

  private fun retryDiscovery(connection: BluetoothGatt) {
    if (discoveryAttempts >= MAX_DISCOVERY_ATTEMPTS) {
      fail("ScootyHUD service not found after $MAX_DISCOVERY_ATTEMPTS attempts")
      connection.disconnect()
      return
    }

    discoveryAttempts++
    log.warn(TAG, "service missing, refreshing cache and retrying ($discoveryAttempts)")
    runCatching { connection.javaClass.getMethod("refresh").invoke(connection) }
    handler.postDelayed({
      if (gatt === connection) connection.discoverServices()
    }, DISCOVERY_RETRY_MS)
  }

  private fun handleDisconnected(connection: BluetoothGatt, status: Int) {
    if (gatt !== connection) return

    log.warn(TAG, "disconnected (status $status)")
    closeGatt()
    clearWriteQueue()
    setState(LinkState.DISCONNECTED, null)
    listener?.onDisconnected()
    scheduleReconnect()
  }

  private fun scheduleReconnect() {
    if (deviceAddress == null || !shouldReconnect) return

    cancelReconnect()
    val delay = (RECONNECT_BASE_MS shl reconnectAttempts.coerceAtMost(MAX_BACKOFF_SHIFT))
      .coerceAtMost(RECONNECT_MAX_MS)
    reconnectAttempts++
    log.info(TAG, "reconnect attempt $reconnectAttempts in $delay ms")

    val runnable = Runnable {
      reconnectRunnable = null
      if (shouldReconnect && state != LinkState.CONNECTED) connectNow()
    }
    reconnectRunnable = runnable
    handler.postDelayed(runnable, delay)
  }

  private fun cancelReconnect() {
    reconnectRunnable?.let { runnable -> handler.removeCallbacks(runnable) }
    reconnectRunnable = null
  }

  private fun closeGatt() {
    navCharacteristic = null
    val connection = gatt ?: return
    gatt = null
    runCatching {
      connection.disconnect()
      connection.close()
    }
  }

  private fun clearWriteQueue() {
    synchronized(lock) {
      writeQueue.clear()
      writing = false
    }
  }

  private fun setState(state: LinkState, deviceName: String?) {
    this.state = state
    listener?.onStateChanged(state, deviceName)
  }

  private fun fail(message: String) {
    log.error(TAG, message)
    listener?.onError(message)
  }

  private fun failAndRetry(message: String) {
    fail(message)
    scheduleReconnect()
  }

  private companion object {
    const val TAG = "ble"
    const val DEFAULT_MTU = 23
    const val WRITE_TIMEOUT_MS = 800L
    const val RETRY_DELAY_MS = 40L
    const val RECONNECT_BASE_MS = 1_000L
    const val RECONNECT_MAX_MS = 30_000L
    const val MAX_BACKOFF_SHIFT = 4
    const val MAX_DISCOVERY_ATTEMPTS = 3
    const val DISCOVERY_RETRY_MS = 400L
  }
}
