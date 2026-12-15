package expo.modules.mapsnav

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import java.util.Calendar

data class PhoneStatus(
  val hour: Int,
  val minute: Int,
  val batteryPercent: Int?
)

object PhoneStatusReader {
  fun read(context: Context): PhoneStatus {
    val now = Calendar.getInstance()
    return PhoneStatus(
      hour = now.get(Calendar.HOUR_OF_DAY),
      minute = now.get(Calendar.MINUTE),
      batteryPercent = readBatteryPercent(context)
    )
  }

  private fun readBatteryPercent(context: Context): Int? {
    val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
      ?: return null
    val level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    return toBatteryPercent(level, scale)
  }
}

internal fun toBatteryPercent(level: Int, scale: Int): Int? {
  if (scale <= 0 || level !in 0..scale) return null
  val rounded = (level * 100L + scale / 2) / scale
  return rounded.toInt()
}
