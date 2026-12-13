package expo.modules.mapsnav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class HudIconTest {
  @Test
  fun `icons with the same id but different pixels are not equal`() {
    val left = ByteArray(IconBitmap.BYTES) { 1 }
    val right = ByteArray(IconBitmap.BYTES) { 2 }

    assertNotEquals(HudIcon(42, left), HudIcon(42, right))
  }

  @Test
  fun `icons with identical pixels are equal`() {
    val bits = ByteArray(IconBitmap.BYTES) { index -> index.toByte() }

    assertEquals(HudIcon(7, bits), HudIcon(7, bits.copyOf()))
  }

  @Test
  fun `hash code stays derived from the icon id`() {
    val bits = ByteArray(IconBitmap.BYTES)

    assertEquals(HudIcon(9, bits).hashCode(), HudIcon(9, bits.copyOf()).hashCode())
  }
}
