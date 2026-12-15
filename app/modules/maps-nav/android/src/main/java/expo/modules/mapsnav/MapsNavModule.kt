package expo.modules.mapsnav

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import expo.modules.kotlin.exception.Exceptions
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

class MapsNavModule : Module() {
  private val context: Context
    get() = appContext.reactContext ?: throw Exceptions.ReactContextLost()

  override fun definition() = ModuleDefinition {
    Name("MapsNav")
    Events(
      NavController.EVENT_SCAN_RESULT,
      NavController.EVENT_LINK_STATE,
      NavController.EVENT_NAV_STATE,
      NavController.EVENT_ERROR
    )

    OnCreate {
      appContext.reactContext?.let { reactContext -> NavController.initialize(reactContext) }
      NavEvents.bind { name, payload -> sendEvent(name, payload) }
    }

    OnDestroy {
      NavEvents.unbind()
    }

    AsyncFunction("getSetupState") {
      NavController.initialize(context)
      NavController.refreshCallerAlerts()
      mapOf(
        "notificationAccess" to hasNotificationAccess(),
        "batteryUnrestricted" to isBatteryUnrestricted(),
        "captureEnabled" to Prefs(context).captureEnabled,
        "recordCount" to Captures.recordCount(context),
        "lastCaptureAt" to Captures.lastCaptureAt(context),
        "captureDirectory" to Captures.path(context),
        "bluetoothPermission" to NavController.hasBluetoothPermissions(),
        "bluetoothEnabled" to NavController.isBluetoothEnabled(),
        "displayFlipped" to NavController.displayFlipped(),
        "lightTheme" to NavController.lightTheme(),
        "callerNameEnabled" to NavController.callerNameEnabled(),
        "callerPermissions" to NavController.hasCallerPermissions(),
        "linkState" to NavController.linkState(),
        "deviceAddress" to NavController.savedDeviceAddress(),
        "deviceName" to NavController.savedDeviceName()
      )
    }

    AsyncFunction("openNotificationAccessSettings") {
      launchIntent(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    AsyncFunction("openAppInfo") {
      launchIntent(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
          .setData(Uri.fromParts("package", context.packageName, null))
      )
    }

    AsyncFunction("requestBatteryExemption") {
      launchIntent(
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
          .setData(Uri.fromParts("package", context.packageName, null))
      )
    }

    AsyncFunction("requestBluetoothPermissions") {
      requestBluetoothPermissions()
    }

    AsyncFunction("requestCallerPermissions") {
      requestCallerPermissions()
    }

    AsyncFunction("openBluetoothSettings") {
      launchIntent(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    }

    AsyncFunction("setCapture") { enabled: Boolean ->
      Prefs(context).captureEnabled = enabled
    }

    AsyncFunction("exportCapture") {
      "adb pull ${Captures.path(context)}"
    }

    AsyncFunction("exportLogs") {
      "adb pull ${NavController.logFilePath()}"
    }

    AsyncFunction("getLogs") {
      NavController.logs()
    }

    AsyncFunction("clearLogs") {
      NavController.clearLogs()
    }

    AsyncFunction("startScan") {
      NavController.startScan()
    }

    AsyncFunction("stopScan") {
      NavController.stopScan()
    }

    AsyncFunction("selectDevice") { address: String ->
      NavController.selectDevice(address)
    }

    AsyncFunction("forgetDevice") {
      NavController.forgetDevice()
    }

    AsyncFunction("setDisplayFlipped") { flipped: Boolean ->
      NavController.setDisplayFlipped(flipped)
    }

    AsyncFunction("setLightTheme") { light: Boolean ->
      NavController.setLightTheme(light)
    }

    AsyncFunction("setCallerNameEnabled") { enabled: Boolean ->
      NavController.setCallerNameEnabled(enabled)
    }

    AsyncFunction("setOtaMode") { enabled: Boolean ->
      NavController.setOtaMode(enabled)
    }

    AsyncFunction("sendTestFrame") { kind: String ->
      NavController.sendTestFrame(kind)
    }
  }

  private fun requestBluetoothPermissions(): Boolean {
    if (NavController.hasBluetoothPermissions()) return true
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true

    val activity = appContext.currentActivity ?: return false
    val missing = listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
      .filter { permission -> context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED }
    if (missing.isEmpty()) return true

    activity.runOnUiThread {
      activity.requestPermissions(missing.toTypedArray(), BLUETOOTH_PERMISSION_REQUEST)
    }
    return false
  }

  private fun requestCallerPermissions(): Boolean {
    if (NavController.hasCallerPermissions()) return true
    val activity = appContext.currentActivity ?: return false
    val missing = listOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CONTACTS)
      .filter { permission -> context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED }
    if (missing.isEmpty()) return true

    activity.runOnUiThread {
      activity.requestPermissions(missing.toTypedArray(), CALLER_PERMISSION_REQUEST)
    }
    return false
  }

  private fun launchIntent(intent: Intent) {
    val activity = appContext.currentActivity
    if (activity != null) {
      activity.startActivity(intent)
    } else {
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(intent)
    }
  }

  private fun hasNotificationAccess(): Boolean {
    val enabledListeners =
      Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
    return enabledListeners.split(":").any { flattened ->
      ComponentName.unflattenFromString(flattened)?.packageName == context.packageName
    }
  }

  private fun isBatteryUnrestricted(): Boolean {
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return powerManager.isIgnoringBatteryOptimizations(context.packageName)
  }

  private companion object {
    const val BLUETOOTH_PERMISSION_REQUEST = 0x5C00
    const val CALLER_PERMISSION_REQUEST = 0x5C01
  }
}
