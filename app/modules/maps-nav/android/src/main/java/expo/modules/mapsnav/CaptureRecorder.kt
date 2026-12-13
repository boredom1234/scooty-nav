package expo.modules.mapsnav

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Icon
import android.service.notification.StatusBarNotification
import android.view.View
import android.view.ViewGroup
import android.widget.RemoteViews
import android.widget.TextView
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import org.json.JSONArray
import org.json.JSONObject

class CaptureRecorder(context: Context) {
  private val appContext = context.applicationContext
  private val sequence = AtomicInteger(0)
  private val writer = Executors.newSingleThreadExecutor { task ->
    thread(start = false, name = "capture-writer") { task.run() }
  }

  fun capture(sbn: StatusBarNotification, event: String) {
    val record = buildRecord(sbn, event)
    writer.execute { write(record) }
  }

  @Suppress("DEPRECATION")
  private fun buildRecord(sbn: StatusBarNotification, event: String): PendingRecord {
    val notification = sbn.notification
    val images = mutableListOf<Pair<File, Bitmap>>()
    val extras = notification.extras

    val json = JSONObject()
      .put("event", event)
      .put("recordedAt", System.currentTimeMillis())
      .put("package", sbn.packageName)
      .put("notificationId", sbn.id)
      .put("tag", sbn.tag ?: JSONObject.NULL)
      .put("key", sbn.key)
      .put("groupKey", sbn.groupKey)
      .put("postTime", sbn.postTime)
      .put("isOngoing", sbn.isOngoing)
      .put("isClearable", sbn.isClearable)
      .put("flags", notification.flags)
      .put("category", notification.category ?: JSONObject.NULL)
      .put("channelId", notification.channelId)
      .put("priority", notification.priority)
      .put("number", notification.number)
      .put("template", extras.getCharSequence(Notification.EXTRA_TEMPLATE)?.toString() ?: JSONObject.NULL)
      .put("extras", describeExtras(extras, images))
      .put("icons", describeIcons(notification, images))
      .put("actions", describeActions(notification, images))
      .put("contentViewPresent", notification.contentView != null)
      .put("remoteViews", describeAllRemoteViews(notification))

    val fileName = "capture-${System.currentTimeMillis()}-${sequence.incrementAndGet()}.json"
    return PendingRecord(fileName, json, images)
  }

  private fun describeExtras(extras: android.os.Bundle, images: MutableList<Pair<File, Bitmap>>): JSONObject {
    val described = JSONObject()
    for (key in extras.keySet().sorted()) {
      described.put(key, describeValue(extras.get(key), images))
    }
    return described
  }

  private fun describeValue(value: Any?, images: MutableList<Pair<File, Bitmap>>): JSONObject {
    val described = JSONObject().put("type", value?.javaClass?.name ?: "null")
    when (value) {
      null -> described.put("value", JSONObject.NULL)
      is CharSequence -> described.put("value", value.toString())
      is Number, is Boolean -> described.put("value", value)
      is Bitmap -> described.put("value", describeBitmap(value, images))
      is Icon -> described.put("value", describeIcon(value, images))
      is RemoteViews -> described.put("value", describeRemoteViews("extras", value))
      is android.os.Bundle -> described.put("value", describeExtras(value, images))
      is Iterable<*> -> described.put("value", describeList(value, images))
      is Array<*> -> described.put("value", JSONArray(value.map { item -> item?.toString() }))
      is IntArray -> described.put("value", JSONArray(value.toList()))
      is LongArray -> described.put("value", JSONArray(value.toList()))
      is BooleanArray -> described.put("value", JSONArray(value.toList()))
      else -> described.put("value", value.toString())
    }
    return described
  }

  private fun describeList(items: Iterable<*>, images: MutableList<Pair<File, Bitmap>>): JSONArray {
    val described = JSONArray()
    items.take(MAX_LIST_ITEMS).forEach { item ->
      described.put(describeValue(item, images))
    }
    return described
  }

  private fun describeActions(notification: Notification, images: MutableList<Pair<File, Bitmap>>): JSONArray {
    val described = JSONArray()
    notification.actions?.forEachIndexed { position, action ->
      described.put(
        JSONObject()
          .put("index", position)
          .put("title", action.title?.toString() ?: JSONObject.NULL)
          .put("icon", action.getIcon()?.let { describeIcon(it, images) } ?: JSONObject.NULL)
      )
    }
    return described
  }

  private fun describeIcons(notification: Notification, images: MutableList<Pair<File, Bitmap>>): JSONObject {
    val icons = JSONObject()
    notification.smallIcon?.let { icons.put("small", describeIcon(it, images)) }
    notification.getLargeIcon()?.let { icons.put("large", describeIcon(it, images)) }
    return icons
  }

  private fun describeIcon(icon: Icon, images: MutableList<Pair<File, Bitmap>>): JSONObject {
    val described = JSONObject().put("iconType", icon.type)
    val drawable = runCatching { icon.loadDrawable(appContext) }.getOrNull() ?: return described
    val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: DEFAULT_ICON_SIZE
    val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: DEFAULT_ICON_SIZE
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    drawable.setBounds(0, 0, width, height)
    drawable.draw(Canvas(bitmap))
    return described.put("image", describeBitmap(bitmap, images))
  }

  private fun describeBitmap(bitmap: Bitmap, images: MutableList<Pair<File, Bitmap>>): JSONObject {
    val file = imageFile(bitmap)
    images.add(file to bitmap)
    return JSONObject()
      .put("file", file.name)
      .put("width", bitmap.width)
      .put("height", bitmap.height)
  }

  private fun imageFile(bitmap: Bitmap): File {
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    val bytes = ByteBuffer.allocate(pixels.size * Int.SIZE_BYTES).apply { asIntBuffer().put(pixels) }
    val digest = MessageDigest.getInstance("MD5").digest(bytes.array())
    val name = digest.take(HASH_BYTES).joinToString("") { byte -> "%02x".format(byte) }
    return File(Captures.directory(appContext), "img-$name.png")
  }

  private fun describeAllRemoteViews(notification: Notification): JSONArray {
    val described = JSONArray()
    remoteViews(notification).forEach { (name, views) ->
      described.put(describeRemoteViews(name, views))
    }
    return described
  }

  @Suppress("DEPRECATION")
  private fun remoteViews(notification: Notification): List<Pair<String, RemoteViews>> {
    val found = mutableListOf<Pair<String, RemoteViews>>()
    notification.contentView?.let { found.add("content" to it) }
    listOf("getBigContentView" to "big", "getHeadsUpContentView" to "headsUp").forEach { (method, name) ->
      val views = runCatching {
        Notification::class.java.getMethod(method).invoke(notification) as? RemoteViews
      }.getOrNull()
      if (views != null) found.add(name to views)
    }
    return found
  }

  private fun describeRemoteViews(name: String, views: RemoteViews): JSONObject {
    val described = JSONObject()
      .put("name", name)
      .put("layoutId", resourceName(views.layoutId))
    val root = runCatching { views.apply(appContext, null) }.getOrNull()
    if (root == null) {
      described.put("error", "could not inflate")
    } else {
      described.put("view", describeView(root, 0))
    }
    return described
  }

  private fun describeView(view: View, depth: Int): JSONObject {
    val described = JSONObject().put("class", view.javaClass.name)
    if (view.id != View.NO_ID) described.put("id", resourceName(view.id))
    if (view.visibility != View.VISIBLE) described.put("visibility", view.visibility)
    view.contentDescription?.let { described.put("contentDescription", it.toString().take(MAX_TEXT_LENGTH)) }
    if (view is TextView) {
      described.put("text", view.text?.toString()?.take(MAX_TEXT_LENGTH) ?: "")
      described.put("textSize", view.textSize)
    }
    if (depth < MAX_VIEW_DEPTH && view is ViewGroup) {
      val children = JSONArray()
      for (position in 0 until view.childCount) {
        children.put(describeView(view.getChildAt(position), depth + 1))
      }
      described.put("children", children)
    }
    return described
  }

  private fun resourceName(resourceId: Int): String =
    runCatching { appContext.resources.getResourceEntryName(resourceId) }
      .getOrElse { "0x%08X".format(resourceId) }

  private fun write(record: PendingRecord) {
    runCatching {
      val directory = Captures.directory(appContext)
      directory.mkdirs()
      record.images.forEach { (file, bitmap) ->
        if (file.exists()) return@forEach
        FileOutputStream(file).use { stream ->
          bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
      }
      File(directory, record.fileName).writeText(record.json.toString())
    }
  }

  private class PendingRecord(
    val fileName: String,
    val json: JSONObject,
    val images: List<Pair<File, Bitmap>>
  )

  private companion object {
    const val DEFAULT_ICON_SIZE = 64
    const val MAX_VIEW_DEPTH = 12
    const val MAX_TEXT_LENGTH = 400
    const val MAX_LIST_ITEMS = 20
    const val HASH_BYTES = 6
  }
}
