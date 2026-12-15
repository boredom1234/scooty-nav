package expo.modules.mapsnav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneStatusTest {
  @Test
  fun `battery level converts to a rounded percentage`() {
    assertEquals(87, toBatteryPercent(87, 100))
    assertEquals(71, toBatteryPercent(355, 500))
    assertEquals(33, toBatteryPercent(1, 3))
  }

  @Test
  fun `zero and full battery are preserved`() {
    assertEquals(0, toBatteryPercent(0, 100))
    assertEquals(100, toBatteryPercent(100, 100))
  }

  @Test
  fun `invalid battery readings are unknown`() {
    assertNull(toBatteryPercent(50, 0))
    assertNull(toBatteryPercent(-1, 100))
    assertNull(toBatteryPercent(101, 100))
  }
}
