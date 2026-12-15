package expo.modules.mapsnav

import android.content.Context
import android.provider.ContactsContract

class ContactResolver(context: Context) {
  private val resolver = context.applicationContext.contentResolver

  fun lookup(number: String): String? {
    val uri = ContactsContract.PhoneLookup.CONTENT_FILTER_URI.buildUpon()
      .appendPath(number)
      .build()
    return runCatching {
      resolver.query(
        uri,
        arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
        null,
        null,
        null
      )?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
      }
    }.getOrNull()
  }
}
