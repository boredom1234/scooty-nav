package expo.modules.mapsnav

import android.content.Context
import android.service.notification.StatusBarNotification

object NavController {
  private var ready = false
  private lateinit var log: NavLog
  private lateinit var prefs: Prefs
  private lateinit var link: BleLink
  private lateinit var bridge: NavBridge
  private lateinit var callAlerts: CallAlerts
  private var lastPayload: Map<String, Any?>? = null

  @Synchronized
  fun initialize(context: Context) {
    if (ready) return
    val appContext = context.applicationContext
    log = NavLog(appContext)
    prefs = Prefs(appContext)
    link = BleLink(appContext, log)
    bridge = NavBridge(link, log) { PhoneStatusReader.read(appContext) }
    bridge.displayFlipped = prefs.displayFlipped
    bridge.lightTheme = prefs.lightTheme
    callAlerts = CallAlerts(appContext, bridge, log)
    callAlerts.refresh()
    link.listener = listener
    ready = true
    log.info(TAG, "controller ready")
  }

  fun onSnapshot(snapshot: NavSnapshot) {
    if (!ready) return
    ensureConnected()
    bridge.onSnapshot(snapshot)
    emitSnapshot(snapshotPayload(snapshot))
  }

  fun onNavigationEnded() {
    if (!ready) return
    bridge.onNavigationEnded()
    lastPayload = null
    NavEvents.emit(EVENT_NAV_STATE, mapOf("state" to "idle"))
  }

  fun onParserMismatch() {
    if (!ready) return
    log.warn(TAG, "maps guidance text not understood, clearing the display")
    onNavigationEnded()
    NavEvents.emit(
      EVENT_ERROR,
      mapOf("message" to "Maps guidance changed. Reopen the app, and report it if it persists.")
    )
  }

  fun sendTestFrame(kind: String): Boolean {
    if (!ready) return false
    val snapshot = TestFrames.build(kind) ?: return false
    log.info(TAG, "test frame $kind")
    ensureConnected()
    bridge.onSnapshot(snapshot)
    emitSnapshot(snapshotPayload(snapshot))
    return true
  }

  fun startScan() {
    if (ready) link.startScan()
  }

  fun stopScan() {
    if (ready) link.stopScan()
  }

  fun selectDevice(address: String) {
    if (!ready) return
    prefs.deviceAddress = address
    log.info(TAG, "device selected $address")
    link.connect(address)
  }

  fun forgetDevice() {
    if (!ready) return
    prefs.deviceAddress = null
    prefs.deviceName = null
    link.disconnect()
  }

  fun setDisplayFlipped(flipped: Boolean) {
    if (!ready) return
    prefs.displayFlipped = flipped
    bridge.updateDisplayFlipped(flipped)
    log.info(TAG, "display flipped $flipped")
  }

  fun setLightTheme(light: Boolean) {
    if (!ready) return
    prefs.lightTheme = light
    bridge.updateLightTheme(light)
    log.info(TAG, "display light theme $light")
  }

  fun displayFlipped(): Boolean = if (ready) prefs.displayFlipped else false

  fun lightTheme(): Boolean = if (ready) prefs.lightTheme else false

  fun setOtaMode(enabled: Boolean) {
    if (!ready) return
    bridge.sendOta(enabled)
    log.info(TAG, "ota mode $enabled")
  }

  fun onCallNotificationPosted(sbn: StatusBarNotification) {
    if (ready) callAlerts.onNotificationPosted(sbn)
  }

  fun onCallNotificationRemoved(sbn: StatusBarNotification) {
    if (ready) callAlerts.onNotificationRemoved(sbn)
  }

  fun onCallListenerDisconnected() {
    if (ready) callAlerts.onListenerDisconnected()
  }

  fun setCallerNameEnabled(enabled: Boolean) {
    if (!ready) return
    prefs.callerNameEnabled = enabled
    callAlerts.refresh()
    log.info(TAG, "caller name enabled $enabled")
  }

  fun callerNameEnabled(): Boolean = if (ready) prefs.callerNameEnabled else false

  fun hasCallerPermissions(): Boolean = if (ready) callAlerts.hasPermissions() else false

  fun refreshCallerAlerts() {
    if (ready) callAlerts.refresh()
  }

  fun logs(): List<Map<String, Any>> = if (ready) log.snapshot() else emptyList()

  fun clearLogs() {
    if (ready) log.clear()
  }

  fun logFilePath(): String = if (ready) log.filePath() else ""

  fun linkState(): String = if (ready) link.state.name.lowercase() else "disconnected"

  fun savedDeviceAddress(): String? = if (ready) prefs.deviceAddress else null

  fun savedDeviceName(): String? = if (ready) prefs.deviceName else null

  fun hasBluetoothPermissions(): Boolean = if (ready) link.hasPermissions() else false

  fun isBluetoothEnabled(): Boolean = if (ready) link.isBluetoothEnabled() else false

  private fun ensureConnected() {
    val address = prefs.deviceAddress ?: return
    if (link.state == LinkState.DISCONNECTED && !link.isReconnecting) link.connect(address)
  }

  private val listener = object : BleLink.Listener {
    override fun onStateChanged(state: LinkState, deviceName: String?) {
      if (state == LinkState.CONNECTED && deviceName != null) prefs.deviceName = deviceName
      log.info(TAG, "link state ${state.name.lowercase()}")
      NavEvents.emit(EVENT_LINK_STATE, mapOf("state" to state.name.lowercase(), "deviceName" to deviceName))
    }

    override fun onDeviceFound(device: DiscoveredDevice) {
      NavEvents.emit(
        EVENT_SCAN_RESULT,
        mapOf("address" to device.address, "name" to device.name, "rssi" to device.rssi)
      )
    }

    override fun onConnected() = bridge.onLinkConnected()

    override fun onDisconnected() = bridge.onLinkDisconnected()

    override fun onError(message: String) {
      NavEvents.emit(EVENT_ERROR, mapOf("message" to message))
    }
  }

  private fun snapshotPayload(snapshot: NavSnapshot): Map<String, Any?> = mapOf(
    "state" to snapshot.state.name.lowercase(),
    "distanceText" to snapshot.distanceText,
    "distanceMeters" to snapshot.distanceMeters,
    "street" to snapshot.street,
    "instruction" to snapshot.instruction,
    "etaHour" to snapshot.eta?.hour,
    "etaMinute" to snapshot.eta?.minute,
    "remainingMeters" to snapshot.remainingMeters,
    "iconId" to snapshot.icon?.id
  )

  private fun emitSnapshot(payload: Map<String, Any?>) {
    if (payload == lastPayload) return
    lastPayload = payload
    NavEvents.emit(EVENT_NAV_STATE, payload)
  }

  const val EVENT_SCAN_RESULT = "onScanResult"
  const val EVENT_LINK_STATE = "onLinkState"
  const val EVENT_NAV_STATE = "onNavState"
  const val EVENT_ERROR = "onError"

  private const val TAG = "nav"
}
