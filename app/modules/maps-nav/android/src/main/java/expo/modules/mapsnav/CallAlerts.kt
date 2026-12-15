@file:Suppress("DEPRECATION")

package expo.modules.mapsnav

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import java.util.concurrent.Executors

class CallAlerts(
  context: Context,
  private val bridge: NavBridge,
  private val log: NavLog
) {
  private val appContext = context.applicationContext
  private val prefs = Prefs(appContext)
  private val handler = Handler(Looper.getMainLooper())
  private val executor = Executors.newSingleThreadExecutor()
  private val contacts = ContactResolver(appContext)
  private val telephony = appContext.getSystemService(TelephonyManager::class.java)
  private val defaultDialer = runCatching {
    appContext.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
  }.getOrNull()

  private var enabled = false
  private var telephonyRegistered = false
  private var telephonyCallback: TelephonyCallback? = null
  private var phoneStateListener: PhoneStateListener? = null
  private var activeKey: String? = null
  private var activePackage: String? = null
  private var generation = 0

  fun hasPermissions(): Boolean =
    appContext.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED &&
      appContext.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

  fun refresh() {
    enabled = prefs.callerNameEnabled
    val usable = enabled && hasPermissions()
    if (!usable) clearActive()
    syncTelephony(usable)
  }

  fun onNotificationPosted(sbn: StatusBarNotification) {
    if (!prefs.callerNameEnabled || !hasPermissions()) {
      if (activeKey != null) clearActive()
      return
    }
    if (!enabled) refresh()

    val call = CallNotificationParser.parse(sbn)
    if (call == null) {
      if (sbn.key == activeKey) clearActive()
      return
    }
    val telephonyPackage = CallNotificationParser.isTelephonyPackage(call.packageName, defaultDialer)
    val show = CallNotificationParser.shouldShow(
      call.callType,
      call.hasAnswerAction,
      telephonyPackage,
      isTelephonyOffhook()
    )
    if (!show) {
      if (call.key == activeKey) clearActive()
      return
    }
    resolveCaller(call)
  }

  fun onNotificationRemoved(sbn: StatusBarNotification) {
    if (sbn.key == activeKey) clearActive()
  }

  fun onListenerDisconnected() {
    clearActive()
  }

  private fun resolveCaller(call: CallNotification) {
    generation++
    val token = generation
    activeKey = call.key
    activePackage = call.packageName
    executor.execute {
      val contactName = call.number?.let { contacts.lookup(it) }
      val label = CallerLabel.resolve(contactName, call.notifiedName, call.number)
      handler.post {
        if (token != generation) return@post
        bridge.setCaller(label)
        log.info(TAG, "caller alert shown")
      }
    }
  }

  private fun clearActive() {
    val hadCaller = activeKey != null
    generation++
    activeKey = null
    activePackage = null
    bridge.setCaller(null)
    if (hadCaller) log.info(TAG, "caller alert cleared")
  }

  private fun isTelephonyOffhook(): Boolean =
    runCatching { telephony?.callState }.getOrNull() == TelephonyManager.CALL_STATE_OFFHOOK

  private fun handleCallState(state: Int) {
    if (activeKey == null) return
    if (!CallNotificationParser.isTelephonyPackage(activePackage, defaultDialer)) return
    if (state == TelephonyManager.CALL_STATE_OFFHOOK || state == TelephonyManager.CALL_STATE_IDLE) {
      clearActive()
    }
  }

  private fun syncTelephony(shouldRegister: Boolean) {
    if (shouldRegister == telephonyRegistered) return
    if (!shouldRegister) {
      unregisterTelephony()
      return
    }
    val manager = telephony ?: return
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
          override fun onCallStateChanged(state: Int) = handleCallState(state)
        }
        manager.registerTelephonyCallback(appContext.mainExecutor, callback)
        telephonyCallback = callback
      } else {
        registerLegacyPhoneListener(manager)
      }
      telephonyRegistered = true
    }.onFailure {
      telephonyCallback = null
      phoneStateListener = null
      log.warn(TAG, "call state listener unavailable")
    }
  }

  private fun registerLegacyPhoneListener(manager: TelephonyManager) {
    val listener = object : PhoneStateListener() {
      override fun onCallStateChanged(state: Int, phoneNumber: String?) {
        handleCallState(state)
      }
    }
    manager.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
    phoneStateListener = listener
  }

  private fun unregisterTelephony() {
    val manager = telephony
    if (manager != null) {
      runCatching {
        telephonyCallback?.let { manager.unregisterTelephonyCallback(it) }
        phoneStateListener?.let { manager.listen(it, PhoneStateListener.LISTEN_NONE) }
      }
    }
    telephonyCallback = null
    phoneStateListener = null
    telephonyRegistered = false
  }

  private companion object {
    const val TAG = "caller"
  }
}
