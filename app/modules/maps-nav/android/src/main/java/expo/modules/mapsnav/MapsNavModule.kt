package expo.modules.mapsnav

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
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
    Events("onScanResult", "onLinkState", "onNavState", "onError")

    AsyncFunction("getSetupState") {
      val recorder = CaptureRecorder(context)
      mapOf(
        "notificationAccess" to hasNotificationAccess(),
        "batteryUnrestricted" to isBatteryUnrestricted(),
        "captureEnabled" to Prefs(context).captureEnabled,
        "recordCount" to recorder.recordCount(),
        "lastCaptureAt" to recorder.lastCaptureAt(),
        "captureDirectory" to recorder.directoryPath()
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

    AsyncFunction("setCapture") { enabled: Boolean ->
      Prefs(context).captureEnabled = enabled
    }

    AsyncFunction("exportCapture") {
      "adb exec-out run-as ${context.packageName} tar c files/captures > captures.tar"
    }

    AsyncFunction("startScan") {}
    AsyncFunction("stopScan") {}
    AsyncFunction("selectDevice") { _: String -> }
    AsyncFunction("forgetDevice") {}
    AsyncFunction("sendTestFrame") { _: String -> }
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
}
