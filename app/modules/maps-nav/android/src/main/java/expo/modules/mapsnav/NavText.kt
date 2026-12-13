package expo.modules.mapsnav

import kotlin.math.roundToInt

object NavText {
  private val DISTANCE_PATTERN = Regex("([0-9]+(?:\\.[0-9]+)?)\\s*(km|m)\\b", RegexOption.IGNORE_CASE)
  private val ETA_PATTERN = Regex("([0-9]{1,2}):([0-9]{2})\\s*([ap]m)?", RegexOption.IGNORE_CASE)
  private val TOWARDS_PATTERN = Regex("^towards\\s+", RegexOption.IGNORE_CASE)

  fun normalizeAscii(raw: String): String {
    val spaced = raw
      .replace('\u00A0', ' ')
      .replace('\u202F', ' ')
      .replace('\u00B7', '-')
      .replace('\u2022', '-')
      .replace('\u2013', '-')
      .replace('\u2014', '-')
      .replace('\u2026', '.')
      .replace('\u2018', '\'')
      .replace('\u2019', '\'')
      .replace('\u201C', '"')
      .replace('\u201D', '"')
    return buildString(spaced.length) {
      spaced.forEach { character ->
        append(if (character.code in PRINTABLE_ASCII) character else '?')
      }
    }
  }

  fun distanceMeters(text: String?): Int? {
    val match = DISTANCE_PATTERN.find(text ?: return null) ?: return null
    val value = match.groupValues[1].toDoubleOrNull() ?: return null
    return when (match.groupValues[2].lowercase()) {
      "km" -> (value * 1000).roundToInt()
      else -> value.roundToInt()
    }
  }

  fun eta(text: String?): NavSnapshot.Eta? {
    val match = ETA_PATTERN.find(text ?: return null) ?: return null
    var hour = match.groupValues[1].toIntOrNull() ?: return null
    val minute = match.groupValues[2].toIntOrNull() ?: return null
    when (match.groupValues[3].lowercase()) {
      "pm" -> if (hour < 12) hour += 12
      "am" -> if (hour == 12) hour = 0
    }
    if (hour !in 0..23 || minute !in 0..59) return null
    return NavSnapshot.Eta(hour, minute)
  }

  fun stripDistancePrefix(title: String, distanceText: String?): String {
    val normalized = normalizeAscii(title).trim()
    val distance = distanceText?.let { normalizeAscii(it).trim() }
    if (distance.isNullOrEmpty()) return normalized
    return normalized.removePrefix("$distance - ").trim()
  }

  fun streetName(text: String?): String? {
    val normalized = text?.let { normalizeAscii(it).trim() } ?: return null
    if (normalized.isEmpty()) return null
    return TOWARDS_PATTERN.replace(normalized, "").trim().ifEmpty { null }
  }

  private val PRINTABLE_ASCII = 32..126
}
