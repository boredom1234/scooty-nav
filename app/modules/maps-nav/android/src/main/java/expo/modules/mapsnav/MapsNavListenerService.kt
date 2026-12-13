package expo.modules.mapsnav

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class MapsNavListenerService : NotificationListenerService() {
  private val prefs by lazy { Prefs(this) }
  private val recorder by lazy { CaptureRecorder(this) }

  override fun onCreate() {
    super.onCreate()
    NavController.initialize(this)
  }

  override fun onNotificationPosted(sbn: StatusBarNotification) {
    if (sbn.packageName != GOOGLE_MAPS_PACKAGE) return
    if (prefs.captureEnabled) recorder.capture(sbn, "posted")
    NavParser.fromNotification(this, sbn)?.let { snapshot -> NavController.onSnapshot(snapshot) }
  }

  override fun onNotificationRemoved(sbn: StatusBarNotification) {
    if (sbn.packageName != GOOGLE_MAPS_PACKAGE) return
    if (prefs.captureEnabled) recorder.capture(sbn, "removed")
    if (NavParser.isNavigationNotification(sbn)) NavController.onNavigationEnded()
  }

  companion object {
    const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"
  }
}
