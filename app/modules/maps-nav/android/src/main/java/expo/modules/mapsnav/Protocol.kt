package expo.modules.mapsnav

object Protocol {
  const val VERSION = 1
  const val SERVICE_UUID = "6c8f0001-7a5b-4c3d-9e21-5b1f0a7d4e10"
  const val NAV_CHARACTERISTIC_UUID = "6c8f0002-7a5b-4c3d-9e21-5b1f0a7d4e10"
  const val DEVICE_NAME = "ScootyHUD"
  const val PREFERRED_MTU = 185

  private const val TYPE_NAV_STATE = 0x01
  private const val TYPE_TRIP = 0x02
  private const val TYPE_ICON_CHUNK = 0x03
  private const val TYPE_CLEAR = 0x04
  private const val TYPE_HELLO = 0x05
  private const val TYPE_PING = 0x06
  private const val TYPE_SETTINGS = 0x07
  private const val TYPE_OTA = 0x08
  private const val TYPE_PHONE_STATUS = 0x09
  private const val TYPE_CALLER = 0x0A

  private const val FLAG_NAVIGATING = 0x01
  private const val FLAG_REROUTING = 0x02
  private const val FLAG_ARRIVED = 0x04
  private const val FLAG_FLIPPED = 0x01
  private const val FLAG_LIGHT_THEME = 0x02
  private const val OTA_START = 1
  private const val OTA_CANCEL = 0

  private const val UNKNOWN_DISTANCE = 0xFFFFFFFFL
  private const val UNKNOWN_REMAINING = 0xFFFFFFFFL
  private const val UNKNOWN_MINUTES = 0xFFFF
  private const val UNKNOWN_CLOCK = 0xFF
  private const val UNKNOWN_PERCENT = 0xFF

  private const val MAX_STREET_BYTES = 60
  private const val MAX_DISTANCE_TEXT_BYTES = 10
  private const val MAX_PHONE_NAME_BYTES = 20
  private const val MAX_CALLER_NAME_BYTES = 60
  const val MIN_CHUNK_BYTES = 20

  fun hello(phoneName: String): ByteArray {
    val name = asciiBytes(phoneName, MAX_PHONE_NAME_BYTES)
    val frame = ByteArray(3 + name.size)
    frame[0] = TYPE_HELLO.toByte()
    frame[1] = VERSION.toByte()
    frame[2] = name.size.toByte()
    name.copyInto(frame, 3)
    return frame
  }

  fun navState(snapshot: NavSnapshot): ByteArray {
    val displayText = snapshot.street ?: snapshot.instruction ?: ""
    val street = asciiBytes(displayText, MAX_STREET_BYTES)
    val distanceText = asciiBytes(snapshot.distanceText ?: "", MAX_DISTANCE_TEXT_BYTES)
    val frame = ByteArray(9 + street.size + distanceText.size)
    var index = 0
    frame[index++] = TYPE_NAV_STATE.toByte()
    frame[index++] = flagsFor(snapshot.state).toByte()
    frame.putU32(index, snapshot.distanceMeters?.toLong() ?: UNKNOWN_DISTANCE)
    index += 4
    frame[index++] = (snapshot.icon?.id ?: 0).toByte()
    frame[index++] = street.size.toByte()
    street.copyInto(frame, index)
    index += street.size
    frame[index++] = distanceText.size.toByte()
    distanceText.copyInto(frame, index)
    return frame
  }

  fun trip(info: TripInfo): ByteArray {
    val frame = ByteArray(9)
    frame[0] = TYPE_TRIP.toByte()
    frame.putU16(1, info.remainingMinutes ?: UNKNOWN_MINUTES)
    frame.putU32(3, info.remainingMeters?.toLong() ?: UNKNOWN_REMAINING)
    frame[7] = (info.eta?.hour ?: UNKNOWN_CLOCK).toByte()
    frame[8] = (info.eta?.minute ?: UNKNOWN_CLOCK).toByte()
    return frame
  }

  fun iconChunks(icon: HudIcon, chunkSize: Int): List<ByteArray> {
    val payloadSize = chunkSize.coerceAtLeast(MIN_CHUNK_BYTES)
    val total = (icon.bits.size + payloadSize - 1) / payloadSize
    return (0 until total).map { index ->
      val start = index * payloadSize
      val payload = icon.bits.copyOfRange(start, minOf(start + payloadSize, icon.bits.size))
      val frame = ByteArray(4 + payload.size)
      frame[0] = TYPE_ICON_CHUNK.toByte()
      frame[1] = icon.id.toByte()
      frame[2] = index.toByte()
      frame[3] = total.toByte()
      payload.copyInto(frame, 4)
      frame
    }
  }

  fun clear(): ByteArray = byteArrayOf(TYPE_CLEAR.toByte())

  fun ping(): ByteArray = byteArrayOf(TYPE_PING.toByte())

  fun settings(flipped: Boolean, lightTheme: Boolean): ByteArray {
    val flags = (if (flipped) FLAG_FLIPPED else 0) or (if (lightTheme) FLAG_LIGHT_THEME else 0)
    return byteArrayOf(TYPE_SETTINGS.toByte(), flags.toByte())
  }

  fun ota(start: Boolean): ByteArray =
    byteArrayOf(TYPE_OTA.toByte(), (if (start) OTA_START else OTA_CANCEL).toByte())

  fun phoneStatus(status: PhoneStatus): ByteArray = byteArrayOf(
    TYPE_PHONE_STATUS.toByte(),
    status.hour.toByte(),
    status.minute.toByte(),
    (status.batteryPercent ?: UNKNOWN_PERCENT).toByte()
  )

  fun caller(name: String?): ByteArray {
    if (name.isNullOrBlank()) return byteArrayOf(TYPE_CALLER.toByte(), 0)
    val bytes = asciiBytes(name, MAX_CALLER_NAME_BYTES)
    val frame = ByteArray(2 + bytes.size)
    frame[0] = TYPE_CALLER.toByte()
    frame[1] = bytes.size.toByte()
    bytes.copyInto(frame, 2)
    return frame
  }

  fun iconChunkSize(mtu: Int): Int = (mtu - 3 - 4).coerceAtLeast(MIN_CHUNK_BYTES)

  private fun flagsFor(state: NavState): Int = when (state) {
    NavState.IDLE -> 0
    NavState.NAVIGATING -> FLAG_NAVIGATING
    NavState.REROUTING -> FLAG_NAVIGATING or FLAG_REROUTING
    NavState.ARRIVED -> FLAG_NAVIGATING or FLAG_ARRIVED
  }

  private fun asciiBytes(text: String, maxBytes: Int): ByteArray {
    val bytes = NavText.normalizeAscii(text).toByteArray(Charsets.US_ASCII)
    return if (bytes.size <= maxBytes) bytes else bytes.copyOf(maxBytes)
  }

  private fun ByteArray.putU16(offset: Int, value: Int) {
    this[offset] = (value and 0xFF).toByte()
    this[offset + 1] = ((value shr 8) and 0xFF).toByte()
  }

  private fun ByteArray.putU32(offset: Int, value: Long) {
    this[offset] = (value and 0xFF).toByte()
    this[offset + 1] = ((value shr 8) and 0xFF).toByte()
    this[offset + 2] = ((value shr 16) and 0xFF).toByte()
    this[offset + 3] = ((value shr 24) and 0xFF).toByte()
  }
}
