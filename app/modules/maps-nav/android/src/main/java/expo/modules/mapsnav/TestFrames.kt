package expo.modules.mapsnav

import java.util.Calendar
import kotlin.math.abs

object TestFrames {
  const val STRAIGHT = "straight"
  const val LEFT = "left"
  const val RIGHT = "right"
  const val ROUNDABOUT = "roundabout"
  const val REROUTE = "reroute"
  const val ARRIVE = "arrive"

  fun build(kind: String): NavSnapshot? {
    val eta = minutesFromNow(18)
    return when (kind) {
      STRAIGHT -> snapshot(NavState.NAVIGATING, 300, "300 m", "Outer Ring Rd", "Continue straight", eta, 6400, straightIcon())
      LEFT -> snapshot(NavState.NAVIGATING, 120, "120 m", "10th Cross Rd", "Turn left onto 10th Cross Rd", eta, 4100, leftIcon())
      RIGHT -> snapshot(NavState.NAVIGATING, 60, "60 m", "Devarachikkanahalli Rd", "Turn right onto Devarachikkanahalli Rd", eta, 2200, rightIcon())
      ROUNDABOUT -> snapshot(NavState.NAVIGATING, 45, "45 m", "Jayanagar 4th Block", "At the roundabout, take the 2nd exit", eta, 1800, roundaboutIcon())
      REROUTE -> snapshot(NavState.REROUTING, 180, "180 m", "Rerouting", "Rerouting", eta, 3000, straightIcon())
      ARRIVE -> snapshot(NavState.ARRIVED, 0, "0 m", "Destination", "Arrived", eta, 0, arriveIcon())
      else -> null
    }
  }

  private fun snapshot(
    state: NavState,
    meters: Int,
    distanceText: String,
    street: String,
    instruction: String,
    eta: NavSnapshot.Eta,
    remainingMeters: Int,
    icon: HudIcon
  ) = NavSnapshot(state, meters, distanceText, street, instruction, eta, remainingMeters, icon)

  private fun minutesFromNow(minutes: Int): NavSnapshot.Eta {
    val calendar = Calendar.getInstance().apply { add(Calendar.MINUTE, minutes) }
    return NavSnapshot.Eta(calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE))
  }

  private fun icon(shape: (Int, Int) -> Boolean): HudIcon {
    val bits = ByteArray(IconBitmap.BYTES)
    for (row in 0 until IconBitmap.SIZE) {
      for (column in 0 until IconBitmap.SIZE) {
        if (shape(column, row)) {
          val index = row * IconBitmap.SIZE + column
          bits[index / 8] = (bits[index / 8].toInt() or (0x80 ushr (index % 8))).toByte()
        }
      }
    }
    return HudIcon(IconBitmap.idOf(bits), bits)
  }

  private fun straightIcon() = icon { x, y -> (x in 21..26 && y in 22..42) || (y in 6..24 && abs(x - 23) <= (y - 6) / 2) }

  private fun leftIcon() = icon { x, y -> (y in 20..27 && x in 8..40) || (x in 4..26 && abs(y - 23) <= (x - 4) * 0.55) }

  private fun rightIcon() = icon { x, y -> (y in 20..27 && x in 8..40) || (x in 22..44 && abs(y - 23) <= (44 - x) * 0.55) }

  private fun roundaboutIcon() = icon { x, y ->
    val distance = (x - 24) * (x - 24) + (y - 24) * (y - 24)
    distance in 64..196
  }

  private fun arriveIcon() = icon { x, y -> (x - 24) * (x - 24) + (y - 24) * (y - 24) <= 144 }
}
