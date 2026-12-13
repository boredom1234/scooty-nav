package expo.modules.mapsnav

enum class NavState { IDLE, NAVIGATING, REROUTING, ARRIVED }

class HudIcon(val id: Int, val bits: ByteArray) {
  override fun equals(other: Any?): Boolean =
    other is HudIcon && other.id == id && other.bits.contentEquals(bits)

  override fun hashCode(): Int = id
}

class NavSnapshot(
  val state: NavState,
  val distanceMeters: Int?,
  val distanceText: String?,
  val street: String?,
  val instruction: String?,
  val eta: Eta?,
  val remainingMeters: Int?,
  val icon: HudIcon?
) {
  data class Eta(val hour: Int, val minute: Int)
}

class TripInfo(
  val remainingMinutes: Int?,
  val remainingMeters: Int?,
  val eta: NavSnapshot.Eta?
)
