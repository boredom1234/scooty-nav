package expo.modules.mapsnav

import android.content.Context
import java.io.File

object Captures {
  private const val DIR_NAME = "captures"

  fun directory(context: Context): File {
    val appContext = context.applicationContext
    val base = appContext.getExternalFilesDir(null) ?: appContext.filesDir
    return File(base, DIR_NAME)
  }

  fun recordCount(context: Context): Int =
    directory(context).listFiles { file -> file.name.endsWith(".json") }?.size ?: 0

  fun lastCaptureAt(context: Context): Long? =
    directory(context).listFiles()?.maxOfOrNull { file -> file.lastModified() }

  fun path(context: Context): String = directory(context).absolutePath
}
