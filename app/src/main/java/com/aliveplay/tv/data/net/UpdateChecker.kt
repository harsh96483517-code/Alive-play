package com.aliveplay.tv.data.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class UpdateInfo(val version: String, val notes: String, val pageUrl: String, val apkUrl: String?)

/** Checks the latest GitHub Release of "owner/repo" and compares it with the installed version. */
object UpdateChecker {
    private val repoRegex = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")
    fun isValidRepo(s: String) = repoRegex.matches(s.trim())

    private fun nums(v: String): List<Int> =
        Regex("\\d+").findAll(v.substringBefore('-')).mapNotNull { it.value.toIntOrNull() }.toList()

    fun isNewer(remote: String, current: String): Boolean {
        val a = nums(remote); val b = nums(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Success(null) = already up to date. */
    suspend fun check(repo: String, currentVersion: String): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        if (!isValidRepo(repo)) return@withContext Result.failure(Exception("Repository must look like owner/repo"))
        try {
            val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()
            val req = Request.Builder()
                .url("https://api.github.com/repos/${repo.trim()}/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "AlivePlay")
                .build()
            client.newCall(req).execute().use { r ->
                if (r.code == 404) return@withContext Result.failure(Exception("No GitHub Release found in ${repo.trim()}. Publish a release (push a tag like v1.0.1) first."))
                if (!r.isSuccessful) return@withContext Result.failure(Exception("GitHub returned error ${r.code}"))
                val j = JSONObject(r.body?.string().orEmpty())
                val tag = j.optString("tag_name")
                if (tag.isBlank() || !isNewer(tag, currentVersion)) return@withContext Result.success(null)
                var apk: String? = null
                val assets = j.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        if (a.optString("name").endsWith(".apk", true)) { apk = a.optString("browser_download_url"); break }
                    }
                }
                Result.success(UpdateInfo(tag, j.optString("body"), j.optString("html_url"), apk))
            }
        } catch (e: java.net.UnknownHostException) {
            Result.failure(Exception("No internet connection"))
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Update check failed"))
        }
    }
}
