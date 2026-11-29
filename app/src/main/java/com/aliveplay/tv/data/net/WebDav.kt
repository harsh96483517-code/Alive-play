package com.aliveplay.tv.data.net

import android.net.Uri
import android.util.Base64
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URI
import java.util.concurrent.TimeUnit

data class DavEntry(val name: String, val url: String, val isDir: Boolean, val size: Long)

object NetAuth {
    fun basic(user: String, pass: String): Map<String, String> {
        if (user.isBlank()) return emptyMap()
        val token = Base64.encodeToString("$user:$pass".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return mapOf("Authorization" to "Basic $token")
    }
}

object WebDav {
    private val VIDEO_EXT = setOf("mkv", "mp4", "m4v", "avi", "mov", "webm", "ts", "mts", "m2ts", "flv", "wmv", "mpg", "mpeg", "3gp", "vob", "ogv")

    fun isVideo(name: String) = name.substringAfterLast('.', "").lowercase() in VIDEO_EXT

    suspend fun list(url: String, headers: Map<String, String>, timeoutSec: Int): Result<List<DavEntry>> =
        withContext(Dispatchers.IO) {
            try {
                val client = OkHttpClient.Builder()
                    .connectTimeout(timeoutSec.toLong(), TimeUnit.SECONDS)
                    .readTimeout(timeoutSec.toLong(), TimeUnit.SECONDS)
                    .build()
                val body = "<?xml version=\"1.0\"?><d:propfind xmlns:d=\"DAV:\"><d:prop><d:resourcetype/><d:getcontentlength/></d:prop></d:propfind>"
                    .toRequestBody("application/xml".toMediaType())
                val req = Request.Builder().url(url).method("PROPFIND", body).header("Depth", "1").apply {
                    headers.forEach { (k, v) -> header(k, v) }
                }.build()
                client.newCall(req).execute().use { resp ->
                    if (resp.code == 401 || resp.code == 403) return@withContext Result.failure(Exception("Authentication failed (check username and password)"))
                    if (resp.code != 207 && !resp.isSuccessful) return@withContext Result.failure(Exception("Server returned error ${resp.code}"))
                    val text = resp.body?.string().orEmpty()
                    Result.success(parse(url, text))
                }
            } catch (e: java.net.UnknownHostException) {
                Result.failure(Exception("Cannot reach the server (network disconnected or wrong address)"))
            } catch (e: java.net.SocketTimeoutException) {
                Result.failure(Exception("Connection timed out"))
            } catch (e: Exception) {
                Result.failure(Exception(e.message ?: "Network error"))
            }
        }

    private fun parse(baseUrl: String, xml: String): List<DavEntry> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(StringReader(xml))
        val out = ArrayList<DavEntry>()
        val base = URI(baseUrl)
        var href = ""; var isDir = false; var size = 0L; var text = ""
        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    text = ""
                    when (parser.name.lowercase()) {
                        "response" -> { href = ""; isDir = false; size = 0 }
                        "collection" -> isDir = true
                    }
                }
                XmlPullParser.TEXT -> text = parser.text
                XmlPullParser.END_TAG -> when (parser.name.lowercase()) {
                    "href" -> href = text.trim()
                    "getcontentlength" -> size = text.trim().toLongOrNull() ?: 0L
                    "response" -> {
                        val abs = runCatching { base.resolve(href).toString() }.getOrNull()
                        if (abs != null && abs.trimEnd('/') != baseUrl.trimEnd('/')) {
                            val name = Uri.decode(abs.trimEnd('/').substringAfterLast('/'))
                            if (name.isNotBlank() && !name.startsWith(".")) out.add(DavEntry(name, abs, isDir, size))
                        }
                    }
                }
            }
            ev = parser.next()
        }
        return out.sortedWith(compareBy<DavEntry> { !it.isDir }.thenBy { it.name.lowercase() })
    }
}
