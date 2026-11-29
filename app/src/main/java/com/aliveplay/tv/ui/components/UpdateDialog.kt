package com.aliveplay.tv.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.aliveplay.tv.data.net.UpdateInfo

@Composable
fun UpdateDialog(info: UpdateInfo, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var manualUrl by remember { mutableStateOf<String?>(null) }
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    val target = info.apkUrl ?: info.pageUrl
    GlassDialog(onDismiss) {
        Text("Update available: ${info.version}", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (info.notes.isNotBlank()) Text(info.notes.take(400), color = Color(0xFFC8CEDC), fontSize = 15.sp, modifier = Modifier.width(520.dp))
        manualUrl?.let { Text("No browser found on this device. Download manually from:\n$it", color = Color(0xFFFFD54F), fontSize = 14.sp, modifier = Modifier.width(520.dp)) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PillButton("Download", {
                try {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    onDismiss()
                } catch (e: Exception) { manualUrl = target }
            }, focusRequester = fr)
            PillButton("Later", onDismiss)
        }
    }
}
