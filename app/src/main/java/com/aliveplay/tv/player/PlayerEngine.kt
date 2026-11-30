package com.aliveplay.tv.player
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.common.audio.AudioProcessor

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import com.aliveplay.tv.domain.model.AppSettings
import com.aliveplay.tv.domain.model.PlayItem
import com.aliveplay.tv.domain.model.SubFile

object SubtitleSupport {
    fun mimeFor(name: String): String? = when (name.substringAfterLast('.', "").lowercase()) {
        "srt" -> MimeTypes.APPLICATION_SUBRIP
        "ass", "ssa" -> MimeTypes.TEXT_SSA
        "vtt" -> MimeTypes.TEXT_VTT
        "ttml", "xml", "dfxp" -> MimeTypes.APPLICATION_TTML
        else -> null
    }

    fun guessLanguage(name: String): String? =
        name.substringBeforeLast('.').substringAfterLast('.', "").takeIf { it.length in 2..3 && it.all(Char::isLetter) }
}

/** Owns one ExoPlayer configured for low-RAM TVs, decoder preferences and sideloaded subtitles. */
class PlayerEngine(context: Context, headers: Map<String, String>, settings: AppSettings) {
    private val appCtx = context.applicationContext
    val player: ExoPlayer
    private var item: PlayItem? = null
    private val extraSubs = ArrayList<SubFile>()
    private val levelProcessor = AudioLevelProcessor()

    /** Current loudness 0..1 of the audio being played (drives the music wave). */
    fun audioLevel(): Float = levelProcessor.level

    init {
        val am = appCtx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val low = am.isLowRamDevice || am.memoryClass <= 128

        val loadBuilder = DefaultLoadControl.Builder()
            .setBufferDurationsMs(if (low) 10_000 else 20_000, if (low) 25_000 else 50_000, 1_500, 3_000)
        if (low) loadBuilder.setTargetBufferBytes(16 * 1024 * 1024)
        val loadControl = loadBuilder.build()

        val selector = MediaCodecSelector { mime, secure, tunneling ->
            val infos = MediaCodecSelector.DEFAULT.getDecoderInfos(mime, secure, tunneling)
            if (settings.preferHardwareDecoding) infos else infos.sortedBy { !it.softwareOnly }
        }
        val renderers = object : DefaultRenderersFactory(appCtx) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink =
                DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf<AudioProcessor>(levelProcessor))
                    .build()
        }
            .setEnableDecoderFallback(settings.decoderFallback)
            .setMediaCodecSelector(selector)

        val trackSelector = DefaultTrackSelector(appCtx)
        trackSelector.setParameters(
            trackSelector.buildUponParameters()
                .setPreferredAudioLanguage(settings.preferredAudioLang.ifBlank { null })
                .setPreferredTextLanguage(settings.preferredSubtitleLang.ifBlank { null })
                .build()
        )

        val timeoutMs = settings.networkTimeoutSec * 1000
        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(timeoutMs)
            .setReadTimeoutMs(timeoutMs)
            .setDefaultRequestProperties(headers)
        val extractors = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setTsExtractorFlags(DefaultTsPayloadReaderFactory.FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS)
        val sourceFactory = DefaultMediaSourceFactory(DefaultDataSource.Factory(appCtx, http), extractors)

        player = ExoPlayer.Builder(appCtx, renderers)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(sourceFactory)
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
        player.skipSilenceEnabled = settings.skipSilence
    }

    private fun build(it: PlayItem, selectLastExtra: Boolean): MediaItem {
        val all = it.subtitles + extraSubs
        val configs = all.mapIndexedNotNull { i, s ->
            val mime = SubtitleSupport.mimeFor(s.name) ?: return@mapIndexedNotNull null
            val isDefault = if (selectLastExtra && extraSubs.isNotEmpty()) i == all.lastIndex else i == 0
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(s.uri))
                .setMimeType(mime)
                .setLabel(s.name)
                .setLanguage(SubtitleSupport.guessLanguage(s.name))
                .setSelectionFlags(if (isDefault) C.SELECTION_FLAG_DEFAULT else 0)
                .build()
        }
        return MediaItem.Builder()
            .setUri(it.uri)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(it.title).build())
            .setSubtitleConfigurations(configs)
            .build()
    }

    fun load(playItem: PlayItem, startMs: Long) {
        item = playItem
        player.setMediaItem(build(playItem, false), startMs)
        player.prepare()
        player.playWhenReady = true
    }

    /** Adds an external subtitle to the current video. Returns false if the file type is unsupported. */
    fun addSubtitle(uri: Uri, name: String): Boolean {
        val cur = item ?: return false
        if (SubtitleSupport.mimeFor(name) == null) return false
        extraSubs.add(SubFile(name, uri.toString()))
        val pos = player.currentPosition
        player.setMediaItem(build(cur, true), pos)
        player.prepare()
        player.playWhenReady = true
        return true
    }

    fun release() {
        player.release()
    }
}
