package expo.modules.mapsnav

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class MapsNavListenerService : NotificationListenerService() {
  private val prefs by lazy { Prefs(this) }
  private val recorder by lazy { CaptureRecorder(this) }

  override fun onNotificationPosted(sbn: StatusBarNotification) {
    handle(sbn, "posted")
  }

  override fun onNotificationRemoved(sbn: StatusBarNotification) {
    handle(sbn, "removed")
  }

  private fun handle(sbn: StatusBarNotification, event: String) {
    if (sbn.packageName != GOOGLE_MAPS_PACKAGE) return
    if (prefs.captureEnabled) recorder.capture(sbn, event)
  }

  companion object {
    const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"
  }
}
