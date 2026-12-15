package expo.modules.mapsnav

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.Calendar

class NavBridge(
  private val link: BleLink,
  private val log: NavLog,
  private val readPhoneStatus: () -> PhoneStatus
) {
  private val handler = Handler(Looper.getMainLooper())
  private var latest: NavSnapshot? = null
  private var lastSignature: String? = null
  private var lastSentAt = 0L
  private var lastTripAt = 0L
  private var lastPhoneStatus: PhoneStatus? = null
  private var currentCaller: String? = null
  private var sentIcon: HudIcon? = null
  private var flushScheduled = false
  private var timersRunning = false
  var displayFlipped = false
  var lightTheme = false

  private val pingTask = object : Runnable {
    override fun run() {
      link.write(Protocol.ping())
      handler.postDelayed(this, PING_INTERVAL_MS)
    }
  }

  private val tripTask = object : Runnable {
    override fun run() {
      latest?.let { sendTripIfDue(it) }
      handler.postDelayed(this, TRIP_INTERVAL_MS)
    }
  }

  private val phoneStatusTask = object : Runnable {
    override fun run() {
      sendPhoneStatusIfChanged()
      handler.postDelayed(this, PHONE_STATUS_INTERVAL_MS)
    }
  }

  fun onSnapshot(snapshot: NavSnapshot) {
    latest = snapshot
    scheduleFlush()
  }

  fun onNavigationEnded() {
    latest = null
    lastSignature = null
    link.write(Protocol.clear())
    log.info(TAG, "navigation ended, CLEAR sent")
  }

  fun onLinkConnected() {
    lastSignature = null
    sentIcon = null
    lastTripAt = 0
    lastPhoneStatus = null
    link.write(Protocol.hello(Build.MODEL))
    link.write(Protocol.settings(displayFlipped, lightTheme))
    sendPhoneStatusIfChanged()
    currentCaller?.let { link.write(Protocol.caller(it)) }
    startTimers()
    log.info(TAG, "link connected, HELLO and SETTINGS sent")
  }

  fun updateDisplayFlipped(flipped: Boolean) {
    displayFlipped = flipped
    sendSettings()
  }

  fun updateLightTheme(light: Boolean) {
    lightTheme = light
    sendSettings()
  }

  private fun sendSettings() {
    if (link.state == LinkState.CONNECTED) link.write(Protocol.settings(displayFlipped, lightTheme))
  }

  fun sendOta(start: Boolean) {
    link.write(Protocol.ota(start))
  }

  fun setCaller(name: String?) {
    if (name == currentCaller) return
    currentCaller = name
    if (link.state == LinkState.CONNECTED) link.write(Protocol.caller(name))
  }

  fun onLinkDisconnected() {
    stopTimers()
    lastSignature = null
    lastPhoneStatus = null
    sentIcon = null
  }

  private fun startTimers() {
    if (timersRunning) return
    timersRunning = true
    handler.postDelayed(pingTask, PING_INTERVAL_MS)
    handler.postDelayed(tripTask, TRIP_INTERVAL_MS)
    handler.postDelayed(phoneStatusTask, PHONE_STATUS_INTERVAL_MS)
  }

  private fun stopTimers() {
    timersRunning = false
    handler.removeCallbacks(pingTask)
    handler.removeCallbacks(tripTask)
    handler.removeCallbacks(phoneStatusTask)
  }

  private fun scheduleFlush() {
    val wait = SEND_INTERVAL_MS - (SystemClock.elapsedRealtime() - lastSentAt)
    if (wait <= 0) {
      flush()
      return
    }
    if (flushScheduled) return
    flushScheduled = true
    handler.postDelayed({
      flushScheduled = false
      flush()
    }, wait)
  }

  private fun flush() {
    val snapshot = latest ?: return
    val signature = signatureOf(snapshot)
    if (signature == lastSignature) return

    val icon = snapshot.icon
    if (icon != null && icon != sentIcon) {
      val chunks = Protocol.iconChunks(icon, Protocol.iconChunkSize(link.mtu))
      chunks.forEach { frame -> link.write(frame) }
      sentIcon = icon
      log.info(TAG, "icon ${icon.id} sent over ${chunks.size} chunks")
    }

    link.write(Protocol.navState(snapshot))
    lastSignature = signature
    lastSentAt = SystemClock.elapsedRealtime()
    sendTripIfDue(snapshot)
  }

  private fun sendPhoneStatusIfChanged() {
    if (link.state != LinkState.CONNECTED) return
    val status = readPhoneStatus()
    if (status == lastPhoneStatus) return
    link.write(Protocol.phoneStatus(status))
    lastPhoneStatus = status
  }

  private fun sendTripIfDue(snapshot: NavSnapshot) {
    if (SystemClock.elapsedRealtime() - lastTripAt < TRIP_INTERVAL_MS) return
    val trip = TripInfo(
      remainingMinutes = minutesUntil(snapshot.eta),
      remainingMeters = snapshot.remainingMeters,
      eta = snapshot.eta
    )
    link.write(Protocol.trip(trip))
    lastTripAt = SystemClock.elapsedRealtime()
  }

  private fun minutesUntil(eta: NavSnapshot.Eta?): Int? {
    if (eta == null) return null
    val now = Calendar.getInstance()
    val nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
    val etaMinutes = eta.hour * 60 + eta.minute
    val difference = etaMinutes - nowMinutes
    return when {
      difference in 0..MAX_TRIP_MINUTES -> difference
      difference < 0 -> difference + MINUTES_PER_DAY
      else -> null
    }
  }

  private fun signatureOf(snapshot: NavSnapshot): String = listOf(
    snapshot.state,
    snapshot.distanceText,
    snapshot.street,
    snapshot.instruction,
    snapshot.eta?.hour,
    snapshot.eta?.minute,
    snapshot.remainingMeters,
    snapshot.icon?.bits?.contentHashCode()
  ).joinToString("|")

  private companion object {
    const val TAG = "bridge"
    const val SEND_INTERVAL_MS = 250L
    const val TRIP_INTERVAL_MS = 5_000L
    const val PHONE_STATUS_INTERVAL_MS = 5_000L
    const val PING_INTERVAL_MS = 2_000L
    const val MAX_TRIP_MINUTES = 24 * 60
    const val MINUTES_PER_DAY = 24 * 60
  }
}
