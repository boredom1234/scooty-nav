package expo.modules.mapsnav

object CallerLabel {
  const val UNKNOWN = "UNKNOWN CALLER"
  private val SPACES = Regex("\\s+")

  fun resolve(contactName: String?, notifiedName: String?, number: String?): String =
    usableName(contactName)
      ?: usableName(notifiedName)
      ?: usableNumber(number)
      ?: UNKNOWN

  private fun usableName(raw: String?): String? {
    val text = normalize(raw) ?: return null
    return text.takeIf { candidate -> candidate.any(Char::isLetterOrDigit) }
  }

  private fun usableNumber(raw: String?): String? {
    val text = normalize(raw) ?: return null
    return text.takeIf { candidate -> candidate.any(Char::isDigit) }
  }

  private fun normalize(raw: String?): String? {
    val prepared = raw?.replace(SPACES, " ")?.trim() ?: return null
    val text = NavText.normalizeAscii(prepared).replace(SPACES, " ").trim()
    return text.takeIf { it.isNotEmpty() }
  }
}
