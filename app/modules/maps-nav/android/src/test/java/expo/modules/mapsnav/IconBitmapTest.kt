package expo.modules.mapsnav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconBitmapTest {
  @Test
  fun `bitmap is always 1152 bytes`() {
    val bits = IconBitmap.fromArgb(IntArray(IconBitmap.SIZE * IconBitmap.SIZE), IconBitmap.SIZE, IconBitmap.SIZE)
    assertEquals(1152, bits.size)
  }

  @Test
  fun `lit pixels are packed msb first row by row`() {
    val pixels = IntArray(IconBitmap.SIZE * IconBitmap.SIZE)
    pixels[0] = WHITE
    pixels[7] = WHITE
    pixels[IconBitmap.SIZE + 0] = WHITE

    val bits = IconBitmap.fromArgb(pixels, IconBitmap.SIZE, IconBitmap.SIZE)

    assertEquals(0x81.toByte(), bits[0])
    assertEquals(0x80.toByte(), bits[IconBitmap.SIZE / 8])
  }

  @Test
  fun `transparent pixels are not lit`() {
    val pixels = IntArray(IconBitmap.SIZE * IconBitmap.SIZE)
    pixels[10] = 0x00FFFFFF

    val bits = IconBitmap.fromArgb(pixels, IconBitmap.SIZE, IconBitmap.SIZE)

    assertEquals(0, countLit(bits))
  }

  @Test
  fun `white arrow produces lit pixels and a stable id`() {
    val bits = leftArrow()
    assertTrue(countLit(bits) > 50)
    assertEquals(IconBitmap.idOf(bits), IconBitmap.idOf(bits.copyOf()))
    assertNotEquals(0, IconBitmap.idOf(bits))
  }

  @Test
  fun `different glyphs get different ids`() {
    val left = leftArrow()
    val right = leftArrow().reversedArray()
    assertNotEquals(IconBitmap.idOf(left), IconBitmap.idOf(right))
  }

  @Test
  fun `scaled source images still map into the grid`() {
    val width = 126
    val height = 126
    val pixels = IntArray(width * height) { WHITE }
    val bits = IconBitmap.fromArgb(pixels, width, height)
    assertEquals(IconBitmap.SIZE * IconBitmap.SIZE, countLit(bits))
  }

  private fun leftArrow(): ByteArray {
    val pixels = IntArray(IconBitmap.SIZE * IconBitmap.SIZE)
    for (row in 0 until IconBitmap.SIZE) {
      for (column in 0 until IconBitmap.SIZE) {
        val shaft = row in 40..55 && column in 16..81
        val head = column in 8..54 && kotlin.math.abs(row - 48) <= (column - 8) * 0.55
        if (shaft || head) pixels[row * IconBitmap.SIZE + column] = WHITE
      }
    }
    return IconBitmap.fromArgb(pixels, IconBitmap.SIZE, IconBitmap.SIZE)
  }

  private fun countLit(bits: ByteArray): Int =
    bits.sumOf { byte -> Integer.bitCount(byte.toInt() and 0xFF) }

  private companion object {
    const val WHITE = -1
  }
}
