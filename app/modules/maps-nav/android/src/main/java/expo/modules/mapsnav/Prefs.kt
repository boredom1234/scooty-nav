package expo.modules.mapsnav

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo

class Prefs(context: Context) {
  private val appContext = context.applicationContext
  private val prefs: SharedPreferences =
    appContext.getSharedPreferences("scooty_nav", Context.MODE_PRIVATE)

  var captureEnabled: Boolean
    get() = prefs.getBoolean(KEY_CAPTURE_ENABLED, isDebuggable())
    set(value) = prefs.edit().putBoolean(KEY_CAPTURE_ENABLED, value).apply()

  var deviceAddress: String?
    get() = prefs.getString(KEY_DEVICE_ADDRESS, null)
    set(value) = prefs.edit().putString(KEY_DEVICE_ADDRESS, value).apply()

  var deviceName: String?
    get() = prefs.getString(KEY_DEVICE_NAME, null)
    set(value) = prefs.edit().putString(KEY_DEVICE_NAME, value).apply()

  var displayFlipped: Boolean
    get() = prefs.getBoolean(KEY_DISPLAY_FLIPPED, false)
    set(value) = prefs.edit().putBoolean(KEY_DISPLAY_FLIPPED, value).apply()

  var lightTheme: Boolean
    get() = prefs.getBoolean(KEY_LIGHT_THEME, false)
    set(value) = prefs.edit().putBoolean(KEY_LIGHT_THEME, value).apply()

  var callerNameEnabled: Boolean
    get() = prefs.getBoolean(KEY_CALLER_NAME_ENABLED, false)
    set(value) = prefs.edit().putBoolean(KEY_CALLER_NAME_ENABLED, value).apply()

  private fun isDebuggable(): Boolean =
    (appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

  private companion object {
    const val KEY_CAPTURE_ENABLED = "captureEnabled"
    const val KEY_DEVICE_ADDRESS = "deviceAddress"
    const val KEY_DEVICE_NAME = "deviceName"
    const val KEY_DISPLAY_FLIPPED = "displayFlipped"
    const val KEY_LIGHT_THEME = "lightTheme"
    const val KEY_CALLER_NAME_ENABLED = "callerNameEnabled"
  }
}
