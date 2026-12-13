package expo.modules.mapsnav

import android.os.Handler
import android.os.Looper

object NavEvents {
  private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

  @Volatile
  private var sender: ((String, Map<String, Any?>) -> Unit)? = null

  fun bind(sender: (String, Map<String, Any?>) -> Unit) {
    this.sender = sender
  }

  fun unbind() {
    sender = null
  }

  fun emit(name: String, payload: Map<String, Any?> = emptyMap()) {
    val current = sender ?: return
    mainHandler.post { current(name, payload) }
  }
}
