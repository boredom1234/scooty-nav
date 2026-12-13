package expo.modules.mapsnav

import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavParserTest {
  private val fixtures: List<JSONObject> by lazy {
    val directory = File("../fixtures")
    assertTrue("fixtures directory missing at ${directory.absolutePath}", directory.isDirectory)
    directory.listFiles { file -> file.name.endsWith(".json") }
      ?.sortedBy { file -> file.name }
      ?.map { file -> JSONObject(file.readText()) }
      ?: emptyList()
  }

  @Test
  fun `every fixture parses to a snapshot`() {
    assertTrue("no fixtures found", fixtures.isNotEmpty())
    fixtures.forEach { fixture ->
      val snapshot = NavParser.parse(inputOf(fixture))
      assertNotNull("fixture did not parse: ${fixture}", snapshot)
    }
  }

  @Test
  fun `turn instruction yields distance street and eta`() {
    val fixture = fixtureWithTitle("Turn right")
    val snapshot = NavParser.parse(inputOf(fixture))!!

    assertEquals(NavState.NAVIGATING, snapshot.state)
    assertEquals("260 m", snapshot.distanceText)
    assertEquals(260, snapshot.distanceMeters)
    assertEquals("<STREET>", snapshot.street)
    assertEquals("Turn right onto <STREET>", snapshot.instruction)
    assertEquals(13469, snapshot.remainingMeters)
    assertNotNull(snapshot.eta)
  }

  @Test
  fun `street text in primary info is not treated as a distance`() {
    val fixture = fixtureWithPrimaryStreet()
    val snapshot = NavParser.parse(inputOf(fixture))!!

    assertNull(snapshot.distanceText)
    assertNull(snapshot.distanceMeters)
    assertEquals("<STREET>", snapshot.street)
    assertEquals("Head toward <STREET>", snapshot.instruction)
  }

  @Test
  fun `starting navigation keeps the instruction and has no distance`() {
    val fixture = fixtureWithTitle("Starting navigation")
    val snapshot = NavParser.parse(inputOf(fixture))!!

    assertNull(snapshot.distanceText)
    assertNull(snapshot.street)
    assertEquals("Starting navigation.", snapshot.instruction)
  }

  @Test
  fun `parsed text is ascii only`() {
    val pattern = Regex("[^\\x20-\\x7E]")
    fixtures.forEach { fixture ->
      val snapshot = NavParser.parse(inputOf(fixture)) ?: return@forEach
      listOfNotNull(snapshot.distanceText, snapshot.street, snapshot.instruction).forEach { text ->
        assertTrue("non ascii text: $text", !pattern.containsMatchIn(text))
      }
    }
  }

  @Test
  fun `rerouting text sets the rerouting state`() {
    val snapshot = NavParser.parse(NavInput("Rerouting", "180 m", "Rerouting", null, 0, 0))!!

    assertEquals(NavState.REROUTING, snapshot.state)
  }

  @Test
  fun `arrival text sets the arrived state`() {
    val snapshot = NavParser.parse(NavInput("You have arrived", "0 m", "Destination", null, 0, 0))!!

    assertEquals(NavState.ARRIVED, snapshot.state)
  }

  @Test
  fun `a turn instruction stays navigating`() {
    val fixture = fixtureWithTitle("Turn right")
    val snapshot = NavParser.parse(inputOf(fixture))!!

    assertEquals(NavState.NAVIGATING, snapshot.state)
  }

  private fun fixtureWithTitle(fragment: String): JSONObject =
    fixtures.first { fixture -> titleOf(fixture).contains(fragment, ignoreCase = true) }

  private fun fixtureWithPrimaryStreet(): JSONObject =
    fixtures.first { fixture -> valueOf(fixture, "android.ongoingActivityNoti.primaryInfo").startsWith("towards") }

  private fun titleOf(fixture: JSONObject): String = valueOf(fixture, "android.title")

  private fun valueOf(fixture: JSONObject, key: String): String =
    fixture.optJSONObject("extras")?.optJSONObject(key)?.optString("value") ?: ""

  private fun inputOf(fixture: JSONObject): NavInput {
    val extras = fixture.optJSONObject("extras") ?: JSONObject()
    return NavInput(
      title = text(extras, "android.title"),
      primaryInfo = text(extras, "android.ongoingActivityNoti.primaryInfo"),
      secondaryInfo = text(extras, "android.ongoingActivityNoti.secondaryInfo"),
      subText = text(extras, "android.subText"),
      progress = number(extras, "android.progress"),
      progressMax = number(extras, "android.progressMax")
    )
  }

  private fun text(extras: JSONObject, key: String): String? =
    extras.optJSONObject(key)?.let { entry -> entry.optString("value").ifEmpty { null } }

  private fun number(extras: JSONObject, key: String): Int =
    extras.optJSONObject(key)?.optInt("value", 0) ?: 0
}
