package expo.modules.mapsnav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolTest {
  @Test
  fun `hello matches the golden frame`() {
    assertEquals("05 01 05 50 69 78 65 6C", hex(Protocol.hello("Pixel")))
  }

  @Test
  fun `nav state matches the golden frame`() {
    val snapshot = NavSnapshot(
      state = NavState.NAVIGATING,
      distanceMeters = 300,
      distanceText = "300 m",
      street = "Outer Ring Rd",
      instruction = "Turn right onto Outer Ring Rd",
      eta = null,
      remainingMeters = null,
      icon = HudIcon(0x2A, ByteArray(IconBitmap.BYTES))
    )

    assertEquals(
      "01 01 2C 01 00 00 2A 0D " + asciiHex("Outer Ring Rd") + " 05 " + asciiHex("300 m"),
      hex(Protocol.navState(snapshot))
    )
  }

  @Test
  fun `trip matches the golden frame`() {
    val trip = TripInfo(remainingMinutes = 18, remainingMeters = 6200, eta = NavSnapshot.Eta(14, 35))
    assertEquals("02 12 00 38 18 00 00 0E 23", hex(Protocol.trip(trip)))
  }

  @Test
  fun `unknown trip values use the sentinel bytes`() {
    assertEquals("02 FF FF FF FF FF FF FF FF", hex(Protocol.trip(TripInfo(null, null, null))))
  }

  @Test
  fun `settings frame carries flip and theme flags`() {
    assertEquals("07 00", hex(Protocol.settings(false, false)))
    assertEquals("07 01", hex(Protocol.settings(true, false)))
    assertEquals("07 02", hex(Protocol.settings(false, true)))
    assertEquals("07 03", hex(Protocol.settings(true, true)))
  }

  @Test
  fun `ota frame carries the action`() {
    assertEquals("08 01", hex(Protocol.ota(true)))
    assertEquals("08 00", hex(Protocol.ota(false)))
  }

  @Test
  fun `phone status matches the golden frame`() {
    val status = PhoneStatus(hour = 14, minute = 20, batteryPercent = 87)
    assertEquals("09 0E 14 57", hex(Protocol.phoneStatus(status)))
  }

  @Test
  fun `unknown phone battery uses the sentinel byte`() {
    val status = PhoneStatus(hour = 14, minute = 20, batteryPercent = null)
    assertEquals("09 0E 14 FF", hex(Protocol.phoneStatus(status)))
  }

  @Test
  fun `caller matches the golden frame`() {
    assertEquals("0A 05 52 61 68 75 6C", hex(Protocol.caller("Rahul")))
  }

  @Test
  fun `missing caller clears the alert`() {
    assertEquals("0A 00", hex(Protocol.caller(null)))
    assertEquals("0A 00", hex(Protocol.caller("  ")))
  }

  @Test
  fun `caller names are ASCII and bounded`() {
    val frame = Protocol.caller("Rahul \u0930\u093e\u0939\u0941\u0932 " + "S".repeat(80))
    val length = frame[1].toInt() and 0xFF
    assertEquals(60, length)
    assertEquals(62, frame.size)
    val name = String(frame.copyOfRange(2, 2 + length), Charsets.US_ASCII)
    assertTrue(name.startsWith("Rahul ?"))
  }

  @Test
  fun `clear and ping are single byte frames`() {
    assertEquals("04", hex(Protocol.clear()))
    assertEquals("06", hex(Protocol.ping()))
  }

  @Test
  fun `icon chunks carry header and payload`() {
    val icon = HudIcon(7, ByteArray(IconBitmap.BYTES) { index -> index.toByte() })
    val chunks = Protocol.iconChunks(icon, chunkSize = 178)

    assertEquals(7, chunks.size)
    assertEquals("03 07 00 07", hex(chunks[0].copyOf(4)))
    assertEquals(4 + 178, chunks[0].size)
    assertEquals(4 + IconBitmap.BYTES - 6 * 178, chunks[6].size)
  }

  @Test
  fun `street names are truncated to sixty bytes`() {
    val snapshot = NavSnapshot(
      state = NavState.NAVIGATING,
      distanceMeters = null,
      distanceText = "300 m",
      street = "S".repeat(80),
      instruction = null,
      eta = null,
      remainingMeters = null,
      icon = null
    )

    val frame = Protocol.navState(snapshot)
    val streetLength = frame[7].toInt() and 0xFF
    assertEquals(60, streetLength)
  }

  @Test
  fun `non ascii street text becomes question marks`() {
    val snapshot = NavSnapshot(
      state = NavState.NAVIGATING,
      distanceMeters = null,
      distanceText = "50 m",
      street = "Ring \u0915 Road",
      instruction = null,
      eta = null,
      remainingMeters = null,
      icon = null
    )

    val frame = Protocol.navState(snapshot)
    val streetLength = frame[7].toInt() and 0xFF
    val street = String(frame.copyOfRange(8, 8 + streetLength), Charsets.US_ASCII)
    assertEquals("Ring ? Road", street)
  }

  @Test
  fun `flags reflect the state`() {
    assertEquals(0x01, flagsOf(NavState.NAVIGATING))
    assertEquals(0x03, flagsOf(NavState.REROUTING))
    assertEquals(0x05, flagsOf(NavState.ARRIVED))
    assertEquals(0x00, flagsOf(NavState.IDLE))
  }

  @Test
  fun `icon chunk size adapts to mtu`() {
    assertEquals(178, Protocol.iconChunkSize(185))
    assertEquals(20, Protocol.iconChunkSize(23))
  }

  @Test
  fun `every nav state frame fits a 185 byte mtu`() {
    val snapshot = NavSnapshot(
      state = NavState.NAVIGATING,
      distanceMeters = 1200,
      distanceText = "1.2 km",
      street = "S".repeat(60),
      instruction = null,
      eta = null,
      remainingMeters = null,
      icon = null
    )
    assertTrue(Protocol.navState(snapshot).size <= Protocol.PREFERRED_MTU - 3)
  }

  private fun flagsOf(state: NavState): Int {
    val snapshot = NavSnapshot(state, null, null, null, "x", null, null, null)
    return Protocol.navState(snapshot)[1].toInt() and 0xFF
  }

  private fun hex(bytes: ByteArray): String =
    bytes.joinToString(" ") { byte -> "%02X".format(byte) }

  private fun asciiHex(text: String): String = hex(text.toByteArray(Charsets.US_ASCII))
}
