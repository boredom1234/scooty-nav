package expo.modules.mapsnav

import java.util.Calendar
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

object TestFrames {
  const val STRAIGHT = "straight"
  const val SLIGHT_LEFT = "slightLeft"
  const val SLIGHT_RIGHT = "slightRight"
  const val TURN_LEFT = "turnLeft"
  const val TURN_RIGHT = "turnRight"
  const val SHARP_LEFT = "sharpLeft"
  const val SHARP_RIGHT = "sharpRight"
  const val U_TURN = "uTurn"
  const val ROUNDABOUT = "roundabout"
  const val REROUTE = "reroute"
  const val ARRIVE = "arrive"

  fun build(kind: String): NavSnapshot? {
    val eta = minutesFromNow(18)
    return when (kind) {
      STRAIGHT -> snapshot(NavState.NAVIGATING, 300, "300 m", "Outer Ring Rd", "Continue straight", eta, 6400, turnIcon(path(48.0 to 86.0, 48.0 to 30.0)))
      SLIGHT_LEFT -> snapshot(NavState.NAVIGATING, 120, "120 m", "10th Cross Rd", "Keep left toward 10th Cross Rd", eta, 4100, turnIcon(path(60.0 to 86.0, 60.0 to 62.0, 42.0 to 34.0)))
      SLIGHT_RIGHT -> snapshot(NavState.NAVIGATING, 120, "120 m", "10th Cross Rd", "Keep right toward 10th Cross Rd", eta, 4100, turnIcon(path(36.0 to 86.0, 36.0 to 62.0, 54.0 to 34.0)))
      TURN_LEFT -> snapshot(NavState.NAVIGATING, 120, "120 m", "10th Cross Rd", "Turn left onto 10th Cross Rd", eta, 4100, turnIcon(path(62.0 to 86.0, 62.0 to 48.0, 32.0 to 48.0)))
      TURN_RIGHT -> snapshot(NavState.NAVIGATING, 60, "60 m", "Devarachikkanahalli Rd", "Turn right onto Devarachikkanahalli Rd", eta, 2200, turnIcon(path(34.0 to 86.0, 34.0 to 48.0, 64.0 to 48.0)))
      SHARP_LEFT -> snapshot(NavState.NAVIGATING, 45, "45 m", "Jayanagar 4th Block", "Turn sharp left", eta, 1800, turnIcon(path(64.0 to 86.0, 64.0 to 42.0, 34.0 to 66.0)))
      SHARP_RIGHT -> snapshot(NavState.NAVIGATING, 45, "45 m", "Jayanagar 4th Block", "Turn sharp right", eta, 1800, turnIcon(path(32.0 to 86.0, 32.0 to 42.0, 62.0 to 66.0)))
      U_TURN -> snapshot(NavState.NAVIGATING, 80, "80 m", "Outer Ring Rd", "Make a U-turn", eta, 2600, turnIcon(path(64.0 to 86.0, 64.0 to 46.0, 32.0 to 46.0, 32.0 to 74.0)))
      ROUNDABOUT -> snapshot(NavState.NAVIGATING, 45, "45 m", "Jayanagar 4th Block", "At the roundabout, take the 2nd exit", eta, 1800, roundaboutIcon())
      REROUTE -> snapshot(NavState.REROUTING, 180, "180 m", "Rerouting", "Rerouting", eta, 3000, turnIcon(path(48.0 to 86.0, 48.0 to 30.0)))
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

  private data class Pt(val x: Double, val y: Double)

  private fun path(vararg points: Pair<Double, Double>) = points.map { (x, y) -> Pt(x, y) }

  private fun turnIcon(points: List<Pt>): HudIcon {
    val sketch = Sketch()
    points.zipWithNext().forEach { (start, end) -> sketch.line(start, end, HALF_STROKE) }
    val end = points.last()
    val previous = points[points.size - 2]
    val angle = atan2(end.y - previous.y, end.x - previous.x)
    sketch.head(end, angle)
    return sketch.toIcon()
  }

  private fun roundaboutIcon(): HudIcon {
    val sketch = Sketch()
    val steps = 24
    var previous = arcPoint(ARC_START)
    for (step in 1..steps) {
      val point = arcPoint(ARC_START + ARC_SWEEP * step / steps)
      sketch.line(previous, point, HALF_STROKE)
      previous = point
    }
    sketch.head(previous, Math.toRadians(ARC_START + ARC_SWEEP + 90.0))
    return sketch.toIcon()
  }

  private fun arriveIcon(): HudIcon {
    val sketch = Sketch()
    sketch.disc(48.0, 48.0, 16.0)
    sketch.clear(48.0, 48.0, 6.0)
    return sketch.toIcon()
  }

  private fun arcPoint(degrees: Double): Pt {
    val radians = Math.toRadians(degrees)
    return Pt(48.0 + ARC_RADIUS * cos(radians), 48.0 + ARC_RADIUS * sin(radians))
  }

  private class Sketch {
    private val dots = BooleanArray(IconBitmap.SIZE * IconBitmap.SIZE)

    fun line(start: Pt, end: Pt, halfWidth: Double) {
      val minX = (minOf(start.x, end.x) - halfWidth).toInt().coerceAtLeast(0)
      val maxX = (maxOf(start.x, end.x) + halfWidth).toInt().coerceAtMost(IconBitmap.SIZE - 1)
      val minY = (minOf(start.y, end.y) - halfWidth).toInt().coerceAtLeast(0)
      val maxY = (maxOf(start.y, end.y) + halfWidth).toInt().coerceAtMost(IconBitmap.SIZE - 1)
      for (y in minY..maxY) {
        for (x in minX..maxX) {
          if (distanceToSegment(x + 0.5, y + 0.5, start, end) <= halfWidth) set(x, y)
        }
      }
    }

    fun head(tip: Pt, angle: Double) {
      val baseX = tip.x - cos(angle) * 2
      val baseY = tip.y - sin(angle) * 2
      val noseX = tip.x + cos(angle) * HEAD_LENGTH
      val noseY = tip.y + sin(angle) * HEAD_LENGTH
      val perpX = -sin(angle) * HEAD_HALF_WIDTH
      val perpY = cos(angle) * HEAD_HALF_WIDTH
      triangle(
        Pt(noseX, noseY),
        Pt(baseX + perpX, baseY + perpY),
        Pt(baseX - perpX, baseY - perpY)
      )
    }

    fun triangle(a: Pt, b: Pt, c: Pt) {
      for (y in 0 until IconBitmap.SIZE) {
        for (x in 0 until IconBitmap.SIZE) {
          if (inside(x + 0.5, y + 0.5, a, b, c)) set(x, y)
        }
      }
    }

    fun disc(centerX: Double, centerY: Double, radius: Double) {
      circle(centerX, centerY, radius, true)
    }

    fun clear(centerX: Double, centerY: Double, radius: Double) {
      circle(centerX, centerY, radius, false)
    }

    fun toIcon(): HudIcon {
      val bits = ByteArray(IconBitmap.BYTES)
      for (index in dots.indices) {
        if (!dots[index]) continue
        bits[index / 8] = (bits[index / 8].toInt() or (0x80 ushr (index % 8))).toByte()
      }
      return HudIcon(IconBitmap.idOf(bits), bits)
    }

    private fun circle(centerX: Double, centerY: Double, radius: Double, value: Boolean) {
      val minX = (centerX - radius).toInt().coerceAtLeast(0)
      val maxX = (centerX + radius).toInt().coerceAtMost(IconBitmap.SIZE - 1)
      val minY = (centerY - radius).toInt().coerceAtLeast(0)
      val maxY = (centerY + radius).toInt().coerceAtMost(IconBitmap.SIZE - 1)
      for (y in minY..maxY) {
        for (x in minX..maxX) {
          val dx = x + 0.5 - centerX
          val dy = y + 0.5 - centerY
          if (dx * dx + dy * dy <= radius * radius) set(x, y, value)
        }
      }
    }

    private fun set(x: Int, y: Int, value: Boolean = true) {
      dots[y * IconBitmap.SIZE + x] = value
    }

    private fun inside(x: Double, y: Double, a: Pt, b: Pt, c: Pt): Boolean {
      val denominator = (b.y - c.y) * (a.x - c.x) + (c.x - b.x) * (a.y - c.y)
      if (denominator == 0.0) return false
      val first = ((b.y - c.y) * (x - c.x) + (c.x - b.x) * (y - c.y)) / denominator
      val second = ((c.y - a.y) * (x - c.x) + (a.x - c.x) * (y - c.y)) / denominator
      return first >= 0 && second >= 0 && first + second <= 1
    }

    private fun distanceToSegment(x: Double, y: Double, start: Pt, end: Pt): Double {
      val dx = end.x - start.x
      val dy = end.y - start.y
      val lengthSquared = dx * dx + dy * dy
      if (lengthSquared == 0.0) return hypot(x - start.x, y - start.y)
      val projection = (((x - start.x) * dx + (y - start.y) * dy) / lengthSquared).coerceIn(0.0, 1.0)
      return hypot(x - (start.x + projection * dx), y - (start.y + projection * dy))
    }
  }

  private const val HALF_STROKE = 8.0
  private const val HEAD_LENGTH = 18.0
  private const val HEAD_HALF_WIDTH = 14.0
  private const val ARC_RADIUS = 28.0
  private const val ARC_START = 40.0
  private const val ARC_SWEEP = 280.0
}
