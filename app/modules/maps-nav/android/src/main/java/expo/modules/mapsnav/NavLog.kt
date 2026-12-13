package expo.modules.mapsnav

import android.content.Context
import android.util.Log
import java.io.File

class NavLog(context: Context) {
  private val file = File(logDirectory(context), FILE_NAME)
  private val entries = ArrayDeque<LogEntry>()

  fun info(tag: String, message: String) = record(Level.INFO, tag, message)

  fun warn(tag: String, message: String) = record(Level.WARN, tag, message)

  fun error(tag: String, message: String) = record(Level.ERROR, tag, message)

  @Synchronized
  fun snapshot(): List<Map<String, Any>> = entries.map { entry -> entry.toMap() }

  @Synchronized
  fun clear() {
    entries.clear()
    file.delete()
  }

  fun filePath(): String = file.absolutePath

  @Synchronized
  private fun record(level: Level, tag: String, message: String) {
    val entry = LogEntry(System.currentTimeMillis(), level.name, tag, message)
    entries.addLast(entry)
    while (entries.size > MAX_ENTRIES) entries.removeFirst()
    Log.println(level.priority, LOGCAT_TAG, "$tag: $message")
    append(entry)
  }

  private fun append(entry: LogEntry) {
    runCatching {
      file.parentFile?.mkdirs()
      if (file.length() > MAX_FILE_BYTES) file.delete()
      file.appendText("${entry.time} ${entry.level}/${entry.tag} ${entry.message}\n")
    }
  }

  private fun logDirectory(context: Context): File {
    val appContext = context.applicationContext
    val base = appContext.getExternalFilesDir(null) ?: appContext.filesDir
    return File(base, LOG_DIR_NAME)
  }

  class LogEntry(val time: Long, val level: String, val tag: String, val message: String) {
    fun toMap(): Map<String, Any> =
      mapOf("time" to time, "level" to level, "tag" to tag, "message" to message)
  }

  private enum class Level(val priority: Int) {
    INFO(Log.INFO),
    WARN(Log.WARN),
    ERROR(Log.ERROR)
  }

  private companion object {
    const val LOG_DIR_NAME = "logs"
    const val FILE_NAME = "hud.log"
    const val LOGCAT_TAG = "ScootyNav"
    const val MAX_ENTRIES = 300
    const val MAX_FILE_BYTES = 256 * 1024
  }
}
