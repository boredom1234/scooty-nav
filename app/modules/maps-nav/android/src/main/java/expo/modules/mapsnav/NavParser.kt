package expo.modules.mapsnav

import android.content.Context
import android.service.notification.StatusBarNotification

data class NavInput(
  val title: String?,
  val primaryInfo: String?,
  val secondaryInfo: String?,
  val subText: String?,
  val progress: Int,
  val progressMax: Int
)

object NavParser {
  private const val EXTRA_TITLE = "android.title"
  private const val EXTRA_SUBTEXT = "android.subText"
  private const val EXTRA_PRIMARY = "android.ongoingActivityNoti.primaryInfo"
  private const val EXTRA_SECONDARY = "android.ongoingActivityNoti.secondaryInfo"
  private const val EXTRA_PROGRESS = "android.progress"
  private const val EXTRA_PROGRESS_MAX = "android.progressMax"
  private const val NAVIGATION_CATEGORY = "navigation"
  private const val NAVIGATION_GROUP = "navigation_status_notification_group"
  private val REROUTING_PATTERN = Regex("\\brerouting\\b", RegexOption.IGNORE_CASE)
  private val ARRIVED_PATTERN = Regex("^(you have )?arrived\\b", RegexOption.IGNORE_CASE)

  fun fromNotification(context: Context, sbn: StatusBarNotification): NavSnapshot? {
    if (!isNavigationNotification(sbn)) return null
    val notification = sbn.notification
    val icon = notification.smallIcon?.let { IconEncoder.encode(context, it) }
    return parse(
      NavInput(
        title = notification.extras.getCharSequence(EXTRA_TITLE)?.toString(),
        primaryInfo = notification.extras.getCharSequence(EXTRA_PRIMARY)?.toString(),
        secondaryInfo = notification.extras.getCharSequence(EXTRA_SECONDARY)?.toString(),
        subText = notification.extras.getCharSequence(EXTRA_SUBTEXT)?.toString(),
        progress = notification.extras.getInt(EXTRA_PROGRESS, 0),
        progressMax = notification.extras.getInt(EXTRA_PROGRESS_MAX, 0)
      ),
      icon
    )
  }

  fun parse(input: NavInput, icon: HudIcon? = null): NavSnapshot? {
    val primary = input.primaryInfo?.let { NavText.normalizeAscii(it).trim() }?.ifEmpty { null }
    val distanceText = primary?.takeIf { NavText.distanceMeters(it) != null }
    val street = NavText.streetName(input.secondaryInfo)
      ?: primary?.takeIf { distanceText == null }?.let { NavText.streetName(it) }
    val instruction = input.title?.let { NavText.stripDistancePrefix(it, distanceText) }?.ifEmpty { null }
    if (distanceText == null && street == null && instruction == null) return null

    return NavSnapshot(
      state = stateOf(instruction),
      distanceMeters = NavText.distanceMeters(distanceText),
      distanceText = distanceText,
      street = street,
      instruction = instruction,
      eta = NavText.eta(input.subText),
      remainingMeters = remainingMeters(input),
      icon = icon
    )
  }

  fun isNavigationNotification(sbn: StatusBarNotification): Boolean =
    sbn.notification.category == NAVIGATION_CATEGORY ||
      sbn.groupKey?.contains(NAVIGATION_GROUP) == true

  private fun stateOf(instruction: String?): NavState = when {
    instruction == null -> NavState.NAVIGATING
    REROUTING_PATTERN.containsMatchIn(instruction) -> NavState.REROUTING
    ARRIVED_PATTERN.containsMatchIn(instruction) -> NavState.ARRIVED
    else -> NavState.NAVIGATING
  }

  private fun remainingMeters(input: NavInput): Int? {
    if (input.progressMax <= 0) return null
    return (input.progressMax - input.progress).coerceAtLeast(0)
  }
}
