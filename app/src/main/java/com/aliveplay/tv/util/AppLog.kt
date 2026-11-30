package com.aliveplay.tv.util

import com.aliveplay.tv.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Small in-memory debug log (last 200 lines). Every message is redacted before it is stored. */
object AppLog {
    private const val MAX = 200
    private val lines = ArrayDeque<String>()
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version

    private val authHeader = Regex("(?i)(authorization\\s*[:=]\\s*)(basic|bearer)?\\s*\\S+")
    private val secretPair = Regex("(?i)(password|passwd|pwd|token|secret)\\s*[=:]\\s*\\S+")
    private val urlCreds = Regex("(https?://)[^/\\s:@]+:[^/\\s@]+@")

    fun redact(s: String): String = s
        .replace(authHeader, "$1[redacted]")
        .replace(secretPair, "$1=[redacted]")
        .replace(urlCreds, "$1[redacted]@")

    @Synchronized
    fun add(level: String, tag: String, msg: String) {
        val clean = redact(msg)
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        lines.addLast("$time $level/$tag $clean")
        while (lines.size > MAX) lines.removeFirst()
        _version.value = _version.value + 1
        if (BuildConfig.DEBUG) android.util.Log.d(tag, clean)
    }

    fun e(tag: String, msg: String) = add("E", tag, msg)
    fun i(tag: String, msg: String) = add("I", tag, msg)

    @Synchronized
    fun snapshot(): List<String> = lines.toList().asReversed()

    @Synchronized
    fun clear() {
        lines.clear()
        _version.value = _version.value + 1
    }
}
