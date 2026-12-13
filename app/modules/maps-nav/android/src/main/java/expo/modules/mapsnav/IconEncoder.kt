package expo.modules.mapsnav

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Icon
import android.content.Context
import java.security.MessageDigest

object IconBitmap {
  const val SIZE = 96
  const val BYTES = SIZE * SIZE / 8

  fun fromArgb(argb: IntArray, width: Int, height: Int, threshold: Int = 127): ByteArray {
    require(width > 0 && height > 0) { "width and height must be positive" }
    val bits = ByteArray(BYTES)
    for (row in 0 until SIZE) {
      for (column in 0 until SIZE) {
        val sourceX = column * width / SIZE
        val sourceY = row * height / SIZE
        val pixel = argb[sourceY * width + sourceX]
        if (isLit(pixel, threshold)) {
          val index = row * SIZE + column
          bits[index / 8] = (bits[index / 8].toInt() or (0x80 ushr (index % 8))).toByte()
        }
      }
    }
    return bits
  }

  fun idOf(bits: ByteArray): Int {
    val digest = MessageDigest.getInstance("MD5").digest(bits)
    val id = digest[0].toInt() and 0xFF
    return if (id == 0) 1 else id
  }

  private fun isLit(pixel: Int, threshold: Int): Boolean {
    val alpha = (pixel ushr 24) and 0xFF
    val red = (pixel shr 16) and 0xFF
    val green = (pixel shr 8) and 0xFF
    val blue = pixel and 0xFF
    val luminance = (red * 299 + green * 587 + blue * 114) / 1000
    return alpha > threshold && luminance > threshold
  }
}

object IconEncoder {
  fun encode(context: Context, icon: Icon): HudIcon? {
    val drawable = runCatching { icon.loadDrawable(context) }.getOrNull() ?: return null
    val bitmap = Bitmap.createBitmap(IconBitmap.SIZE, IconBitmap.SIZE, Bitmap.Config.ARGB_8888)
    drawable.setBounds(0, 0, IconBitmap.SIZE, IconBitmap.SIZE)
    drawable.draw(Canvas(bitmap))
    val pixels = IntArray(IconBitmap.SIZE * IconBitmap.SIZE)
    bitmap.getPixels(pixels, 0, IconBitmap.SIZE, 0, 0, IconBitmap.SIZE, IconBitmap.SIZE)
    val bits = IconBitmap.fromArgb(pixels, IconBitmap.SIZE, IconBitmap.SIZE)
    return HudIcon(id = IconBitmap.idOf(bits), bits = bits)
  }
}
