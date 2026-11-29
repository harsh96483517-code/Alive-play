package com.aliveplay.tv.ui.developer

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.aliveplay.tv.BuildConfig
import com.aliveplay.tv.ui.components.*
import com.aliveplay.tv.ui.theme.LocalAccent

/** Edit these values to put your own details on the Developer screen. */
object DeveloperInfo {
    const val NAME = "Alive Play Developer"
    const val ROLE = "Android developer"
    const val BIO = "I build Android apps. Alive Play is a TV video player made with Kotlin, Jetpack Compose and Media3."
    /** Label to URL, for example "GitHub" to "https://github.com/yourname". Leave empty to hide. */
    val LINKS: List<Pair<String, String>> = emptyList()
}

@Composable
fun DeveloperScreen(onCodecs: () -> Unit) {
    val ctx = LocalContext.current
    val accent = LocalAccent.current
    var linkError by remember { mutableStateOf<String?>(null) }

    val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
    val dm = ctx.resources.displayMetrics
    val lines = listOf(
        "App" to "Alive Play ${BuildConfig.VERSION_NAME} (${BuildConfig.BUILD_TYPE})",
        "Device" to "${Build.MANUFACTURER} ${Build.MODEL}",
        "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        "RAM" to "${mem.totalMem / 1048576} MB total, ${am.memoryClass} MB per app",
        "Low-RAM mode" to if (am.isLowRamDevice) "Yes (smaller buffers, no blur)" else "No",
        "Screen" to "${dm.widthPixels}x${dm.heightPixels} @ ${dm.densityDpi} dpi",
    )

    ScreenBackground {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 48.dp),
            contentPadding = PaddingValues(vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Text("Developer", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold) }
            item {
                FocusSurface({}, Modifier.fillMaxWidth(), focusedScale = 1.02f, shape = RoundedCornerShape(36.dp)) {
                    Column(Modifier.padding(horizontal = 32.dp, vertical = 22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(DeveloperInfo.NAME, color = accent, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Text(DeveloperInfo.ROLE, color = Color(0xFFA0A8BC), fontSize = 16.sp)
                        Text(DeveloperInfo.BIO, color = Color.White, fontSize = 17.sp)
                    }
                }
            }
            items(DeveloperInfo.LINKS) { (label, url) ->
                PillButton(label, {
                    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    catch (e: Exception) { linkError = url }
                })
            }
            linkError?.let { u -> item { Text("No browser found. Link: $u", color = Color(0xFFFFD54F), fontSize = 14.sp) } }
            item { Text("DEVICE INFO", color = accent, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, modifier = Modifier.padding(top = 14.dp, start = 8.dp)) }
            items(lines) { (k, v) ->
                FocusSurface({}, Modifier.fillMaxWidth(), focusedScale = 1.02f, shape = RoundedCornerShape(50)) {
                    Row(Modifier.padding(horizontal = 32.dp, vertical = 14.dp)) {
                        Text(k, color = Color.White, fontSize = 18.sp, modifier = Modifier.weight(1f))
                        Text(v, color = Color(0xFFA0A8BC), fontSize = 16.sp)
                    }
                }
            }
            item { PillButton("Codec report", onCodecs) }
        }
    }
}
