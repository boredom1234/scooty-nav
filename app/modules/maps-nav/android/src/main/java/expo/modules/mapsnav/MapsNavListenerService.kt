package expo.modules.mapsnav

import android.content.ComponentName
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class MapsNavListenerService : NotificationListenerService() {
  private val prefs by lazy { Prefs(this) }
  private val recorder by lazy { CaptureRecorder(this) }
  private val handler = Handler(Looper.getMainLooper())
  private var unparsedNavPosts = 0

  private val rebind = Runnable {
    runCatching { requestRebind(ComponentName(this, MapsNavListenerService::class.java)) }
  }

  override fun onCreate() {
    super.onCreate()
    NavController.initialize(this)
  }

  override fun onListenerConnected() {
    super.onListenerConnected()
    handler.removeCallbacks(rebind)
    runCatching { activeNotifications }.getOrNull()?.forEach { notification ->
      forward(notification)
      NavController.onCallNotificationPosted(notification)
    }
  }

  override fun onListenerDisconnected() {
    super.onListenerDisconnected()
    NavController.onCallListenerDisconnected()
    handler.removeCallbacks(rebind)
    handler.postDelayed(rebind, REBIND_DELAY_MS)
  }

  override fun onNotificationPosted(sbn: StatusBarNotification) {
    if (sbn.packageName == GOOGLE_MAPS_PACKAGE) {
      if (prefs.captureEnabled) recorder.capture(sbn, "posted")
      forward(sbn)
      return
    }
    NavController.onCallNotificationPosted(sbn)
  }

  override fun onNotificationRemoved(sbn: StatusBarNotification) {
    if (sbn.packageName != GOOGLE_MAPS_PACKAGE) {
      NavController.onCallNotificationRemoved(sbn)
      return
    }
    if (prefs.captureEnabled) recorder.capture(sbn, "removed")
    if (NavParser.isNavigationNotification(sbn)) NavController.onNavigationEnded()
  }

  private fun forward(sbn: StatusBarNotification) {
    if (sbn.packageName != GOOGLE_MAPS_PACKAGE) return
    val snapshot = NavParser.fromNotification(this, sbn)
    if (snapshot != null) {
      unparsedNavPosts = 0
      NavController.onSnapshot(snapshot)
      return
    }
    if (!NavParser.isNavigationNotification(sbn)) return
    if (++unparsedNavPosts == PARSER_MISMATCH_LIMIT) NavController.onParserMismatch()
  }

  companion object {
    const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"
    private const val REBIND_DELAY_MS = 2_000L
    private const val PARSER_MISMATCH_LIMIT = 5
  }
}
