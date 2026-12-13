package expo.modules.mapsnav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NavTextTest {
  @Test
  fun `normalizes typographic characters to ascii`() {
    assertEquals("260 m - Turn right", NavText.normalizeAscii("260\u00A0m \u00B7 Turn right"))
    assertEquals("Arrive 5:43 pm", NavText.normalizeAscii("Arrive 5:43\u202Fpm"))
    assertEquals("Starting navigation.", NavText.normalizeAscii("Starting navigation\u2026"))
    assertEquals("Street ?", NavText.normalizeAscii("Street \u0915"))
  }

  @Test
  fun `parses metres and kilometres`() {
    assertEquals(260, NavText.distanceMeters("260 m"))
    assertEquals(1200, NavText.distanceMeters("1.2 km"))
    assertEquals(0, NavText.distanceMeters("0 m"))
    assertNull(NavText.distanceMeters("towards Main St"))
    assertNull(NavText.distanceMeters(null))
  }

  @Test
  fun `parses twelve hour eta into twenty four hour`() {
    assertEquals(NavSnapshot.Eta(17, 43), NavText.eta("Arrive 5:43 pm"))
    assertEquals(NavSnapshot.Eta(0, 5), NavText.eta("Arrive 12:05 am"))
    assertEquals(NavSnapshot.Eta(12, 30), NavText.eta("Arrive 12:30 pm"))
    assertEquals(NavSnapshot.Eta(9, 15), NavText.eta("9:15"))
    assertNull(NavText.eta("no time here"))
  }

  @Test
  fun `strips the distance prefix from the instruction`() {
    assertEquals(
      "Turn right onto Main St",
      NavText.stripDistancePrefix("260\u00A0m \u00B7 Turn right onto Main St", "260 m")
    )
    assertEquals("Turn left", NavText.stripDistancePrefix("Turn left", null))
  }

  @Test
  fun `removes the towards prefix from a street name`() {
    assertEquals("Main St", NavText.streetName("towards Main St"))
    assertEquals("Main St", NavText.streetName("Towards Main St"))
    assertEquals("Main St", NavText.streetName("Main St"))
    assertNull(NavText.streetName(""))
    assertNull(NavText.streetName(null))
  }
}
