package expo.modules.mapsnav

import android.app.Notification
import android.app.Person
import android.os.Build
import android.os.Bundle
import android.service.notification.StatusBarNotification

data class IncomingCall(
  val key: String,
  val packageName: String,
  val notifiedName: String?,
  val number: String?
)

object CallNotificationParser {
  private const val EXTRA_CALL_TYPE = "android.callType"
  private const val EXTRA_CALL_PERSON = "android.callPerson"
  private const val EXTRA_ANSWER_INTENT = "android.answerIntent"
  private const val CALL_TYPE_INCOMING = 1
  private const val CALL_TYPE_ONGOING = 2
  private const val CALL_TYPE_SCREENING = 3
  private val PHONE_PATTERN = Regex("""\+?\d[\d\s()\-]{4,}\d""")

  fun parse(sbn: StatusBarNotification): IncomingCall? {
    val notification = sbn.notification
    if (notification.category != Notification.CATEGORY_CALL) return null

    val extras = notification.extras
    val callType = extras.getInt(EXTRA_CALL_TYPE, 0)
    if (!isIncomingCallType(callType, extras.containsKey(EXTRA_ANSWER_INTENT))) return null

    val person = callPerson(extras) ?: people(extras).firstOrNull()
    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
    val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
    val notifiedName = person?.name?.toString()?.takeIf { it.isNotBlank() }
      ?: title?.takeIf { it.isNotBlank() }
      ?: text?.takeIf { it.isNotBlank() }
    val number = directNumber(person?.uri?.toString()) ?: findNumber(title) ?: findNumber(text)
    return IncomingCall(sbn.key, sbn.packageName, notifiedName, number)
  }

  internal fun isIncomingCallType(callType: Int, hasAnswerAction: Boolean): Boolean = when (callType) {
    CALL_TYPE_INCOMING -> true
    CALL_TYPE_ONGOING, CALL_TYPE_SCREENING -> false
    else -> hasAnswerAction
  }

  private fun callPerson(extras: Bundle): Person? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      extras.getParcelable(EXTRA_CALL_PERSON, Person::class.java)
    } else {
      @Suppress("DEPRECATION")
      extras.getParcelable(EXTRA_CALL_PERSON)
    }
  }

  private fun people(extras: Bundle): List<Person> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return emptyList()
    val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      extras.getParcelableArrayList(Notification.EXTRA_PEOPLE_LIST, Person::class.java)
    } else {
      @Suppress("DEPRECATION")
      extras.getParcelableArrayList(Notification.EXTRA_PEOPLE_LIST)
    }
    return list.orEmpty()
  }

  private fun directNumber(value: String?): String? {
    val candidate = value?.removePrefix("tel:")?.trim() ?: return null
    return candidate.takeIf { it.count(Char::isDigit) >= MIN_PHONE_DIGITS }
  }

  private fun findNumber(value: String?): String? =
    value?.let { PHONE_PATTERN.find(it)?.value?.trim() }

  private const val MIN_PHONE_DIGITS = 5
}
