package com.aliveplay.tv.data.prefs
import com.aliveplay.tv.domain.model.RepeatPlayMode

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.aliveplay.tv.domain.model.AppSettings
import com.aliveplay.tv.domain.model.AspectMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "alive_settings")

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext private val context: Context) {

    private object K {
        val skip = intPreferencesKey("skip_seconds")
        val speed = floatPreferencesKey("default_speed")
        val autoNext = booleanPreferencesKey("auto_next")
        val resume = booleanPreferencesKey("resume")
        val aspect = stringPreferencesKey("aspect")
        val hw = booleanPreferencesKey("prefer_hw")
        val fallback = booleanPreferencesKey("decoder_fallback")
        val subSize = intPreferencesKey("sub_size")
        val subColor = longPreferencesKey("sub_color")
        val subBg = longPreferencesKey("sub_bg")
        val subDelay = longPreferencesKey("sub_delay")
        val audioLang = stringPreferencesKey("audio_lang")
        val subLang = stringPreferencesKey("sub_lang")
        val skipSilence = booleanPreferencesKey("skip_silence")
        val timeout = intPreferencesKey("net_timeout")
        val accent = longPreferencesKey("accent")
        val updateRepo = stringPreferencesKey("update_repo")
        val autoUpdate = booleanPreferencesKey("auto_update")
        val repeat = stringPreferencesKey("repeat_mode")
        val subPos = floatPreferencesKey("sub_position")
        val subOutline = booleanPreferencesKey("sub_outline")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { read(it) }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { p ->
            val n = transform(read(p))
            p[K.skip] = n.skipSeconds; p[K.speed] = n.defaultSpeed
            p[K.autoNext] = n.autoPlayNext; p[K.resume] = n.resumePlayback
            p[K.aspect] = n.aspectMode.name; p[K.hw] = n.preferHardwareDecoding
            p[K.fallback] = n.decoderFallback
            p[K.subSize] = n.subtitleSizeSp; p[K.subColor] = n.subtitleColor
            p[K.subBg] = n.subtitleBackground; p[K.subDelay] = n.subtitleDelayMs
            p[K.audioLang] = n.preferredAudioLang; p[K.subLang] = n.preferredSubtitleLang
            p[K.skipSilence] = n.skipSilence; p[K.timeout] = n.networkTimeoutSec
            p[K.accent] = n.accentColor
            p[K.updateRepo] = n.updateRepo; p[K.autoUpdate] = n.autoUpdateCheck
            p[K.repeat] = n.repeatMode.name; p[K.subPos] = n.subtitlePosition; p[K.subOutline] = n.subtitleOutline
        }
    }

    private fun read(p: Preferences): AppSettings {
        val d = AppSettings()
        return AppSettings(
            skipSeconds = p[K.skip] ?: d.skipSeconds,
            defaultSpeed = p[K.speed] ?: d.defaultSpeed,
            autoPlayNext = p[K.autoNext] ?: d.autoPlayNext,
            resumePlayback = p[K.resume] ?: d.resumePlayback,
            aspectMode = p[K.aspect]?.let { runCatching { AspectMode.valueOf(it) }.getOrNull() } ?: d.aspectMode,
            preferHardwareDecoding = p[K.hw] ?: d.preferHardwareDecoding,
            decoderFallback = p[K.fallback] ?: d.decoderFallback,
            subtitleSizeSp = p[K.subSize] ?: d.subtitleSizeSp,
            subtitleColor = p[K.subColor] ?: d.subtitleColor,
            subtitleBackground = p[K.subBg] ?: d.subtitleBackground,
            subtitleDelayMs = p[K.subDelay] ?: d.subtitleDelayMs,
            preferredAudioLang = p[K.audioLang] ?: d.preferredAudioLang,
            preferredSubtitleLang = p[K.subLang] ?: d.preferredSubtitleLang,
            skipSilence = p[K.skipSilence] ?: d.skipSilence,
            networkTimeoutSec = p[K.timeout] ?: d.networkTimeoutSec,
            accentColor = p[K.accent] ?: d.accentColor,
            updateRepo = p[K.updateRepo] ?: d.updateRepo,
            autoUpdateCheck = p[K.autoUpdate] ?: d.autoUpdateCheck,
            repeatMode = p[K.repeat]?.let { runCatching { RepeatPlayMode.valueOf(it) }.getOrNull() } ?: d.repeatMode,
            subtitlePosition = p[K.subPos] ?: d.subtitlePosition,
            subtitleOutline = p[K.subOutline] ?: d.subtitleOutline,
        )
    }
}
