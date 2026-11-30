package com.aliveplay.tv.data.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** One shared OkHttp client (connection pool + dispatcher); per-call timeouts via newBuilder(). */
object NetClient {
    val base: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(4, 5, TimeUnit.MINUTES))
        .build()

    fun withTimeout(sec: Int): OkHttpClient = base.newBuilder()
        .connectTimeout(sec.toLong(), TimeUnit.SECONDS)
        .readTimeout(sec.toLong(), TimeUnit.SECONDS)
        .build()

    /** Quick reachability and login check for a saved connection. */
    suspend fun probe(url: String, headers: Map<String, String>, timeoutSec: Int): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val req = Request.Builder().url(url).head().apply { headers.forEach { (k, v) -> header(k, v) } }.build()
                withTimeout(timeoutSec).newCall(req).execute().use { r ->
                    when {
                        r.code == 401 || r.code == 403 -> Result.failure(Exception("Login rejected (check username and password)"))
                        r.isSuccessful || r.code == 405 || r.code == 207 -> Result.success("Server reachable (HTTP ${r.code})")
                        else -> Result.failure(Exception("Server returned error ${r.code}"))
                    }
                }
            } catch (e: java.net.UnknownHostException) {
                Result.failure(Exception("Cannot reach the server (wrong address or no network)"))
            } catch (e: java.net.SocketTimeoutException) {
                Result.failure(Exception("Connection timed out"))
            } catch (e: Exception) {
                Result.failure(Exception(e.message ?: "Network error"))
            }
        }
}
