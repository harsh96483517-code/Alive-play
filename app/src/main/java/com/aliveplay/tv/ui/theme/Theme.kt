package com.aliveplay.tv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

val AliveBg = Color(0xFF0B0F1A)
val AliveSurface = Color(0xFF151B2B)
val AliveAccent = Color(0xFF5B8CFF)

val LocalAccent = compositionLocalOf { AliveAccent }

@Composable
fun AliveTheme(accent: Color = AliveAccent, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAccent provides accent) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = accent, background = AliveBg, surface = AliveSurface,
                onSurface = Color.White, onBackground = Color.White,
            ),
            content = content,
        )
    }
}
