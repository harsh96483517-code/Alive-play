package com.aliveplay.tv.ui.player
import android.view.WindowManager
import android.content.pm.PackageManager
import android.content.ContextWrapper
import android.app.Activity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aliveplay.tv.util.AppLog
import com.aliveplay.tv.domain.error.RecoveryPolicy
import com.aliveplay.tv.domain.error.ErrorMapper
import com.aliveplay.tv.domain.error.ErrorInfo
import androidx.media3.datasource.HttpDataSource

import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.util.TypedValue
import android.view.KeyEvent as AKeyEvent
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import androidx.tv.material3.Text
import com.aliveplay.tv.domain.model.*
import com.aliveplay.tv.player.PlayerEngine
import com.aliveplay.tv.player.SubtitleSupport
import com.aliveplay.tv.ui.components.*
import com.aliveplay.tv.ui.theme.LocalAccent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

private enum class Panel { SPEED, ASPECT, AUDIO, SUBS, VOLUME, BRIGHTNESS, INFO }

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private data class TrackItem(val group: Tracks.Group, val index: Int, val label: String, val selected: Boolean, val supported: Boolean)

private fun codecName(mime: String?): String? = when (mime) {
    null -> null
    MimeTypes.VIDEO_H264 -> "H.264"
    MimeTypes.VIDEO_H265 -> "HEVC"
    MimeTypes.VIDEO_AV1 -> "AV1"
    MimeTypes.VIDEO_VP8 -> "VP8"
    MimeTypes.VIDEO_VP9 -> "VP9"
    MimeTypes.VIDEO_MPEG2 -> "MPEG-2"
    MimeTypes.VIDEO_MP4V -> "MPEG-4"
    MimeTypes.VIDEO_VC1 -> "VC-1"
    MimeTypes.AUDIO_AC3 -> "AC3"
    MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_E_AC3_JOC -> "E-AC3"
    MimeTypes.AUDIO_AAC -> "AAC"
    MimeTypes.AUDIO_DTS -> "DTS"
    MimeTypes.AUDIO_DTS_HD -> "DTS-HD"
    MimeTypes.AUDIO_TRUEHD -> "TrueHD"
    MimeTypes.AUDIO_FLAC -> "FLAC"
    MimeTypes.AUDIO_OPUS -> "Opus"
    MimeTypes.AUDIO_VORBIS -> "Vorbis"
    MimeTypes.AUDIO_MPEG -> "MP3"
    MimeTypes.APPLICATION_SUBRIP -> "SRT"
    MimeTypes.TEXT_SSA -> "ASS/SSA"
    MimeTypes.TEXT_VTT -> "VTT"
    MimeTypes.APPLICATION_TTML -> "TTML"
    else -> mime.substringAfter('/')
}

private fun trackLabel(f: Format, type: Int): String {
    val lang = f.language?.takeIf { it != "und" }?.let { Locale(it).displayLanguage }
    val ch = if (type == C.TRACK_TYPE_AUDIO && f.channelCount > 0) "${f.channelCount}ch" else null
    return listOfNotNull(f.label, lang, codecName(f.sampleMimeType), ch).distinct().joinToString(" • ").ifBlank { "Track" }
}

private fun trackItems(tracks: Tracks, type: Int): List<TrackItem> =
    tracks.groups.filter { it.type == type }.flatMap { g ->
        (0 until g.length).map { i ->
            val label = trackLabel(g.getTrackFormat(i), type)
            val ok = g.isTrackSupported(i)
            TrackItem(g, i, if (ok) label else "$label (unsupported)", g.isTrackSelected(i), ok)
        }
    }

@Composable
fun PlayerScreen(onExit: () -> Unit, vm: PlayerViewModel = hiltViewModel()) {
    var item by remember { mutableStateOf<PlayItem?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val r = vm.resolve()
        if (r == null) loadError = "This video could not be found. It may have been removed, or its storage is disconnected." else item = r
    }
    BackHandler(item == null) { onExit() }

    val cur = item
    when {
        cur != null -> key(cur.uri) {
            PlayerContent(
                item = cur, settings = settings, vm = vm, onExit = onExit,
                onNext = {
                    scope.launch {
                        val n = vm.nextFor(cur.videoId, settings.repeatMode)
                        if (n != null) item = vm.itemFor(n) else onExit()
                    }
                },
                onPrev = { scope.launch { vm.previousOf(cur.videoId)?.let { item = vm.itemFor(it) } } },
            )
        }
        loadError != null -> {
            val fr = remember { FocusRequester() }
            LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
            ScreenBackground {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(loadError ?: "", color = Color(0xFFFF8A80), fontSize = 20.sp)
                    PillButton("Back", onExit, focusRequester = fr)
                }
            }
        }
        else -> Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) { LoadingSpinner() }
    }
}

@Composable
private fun PlayerContent(
    item: PlayItem,
    settings: AppSettings,
    vm: PlayerViewModel,
    onExit: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { PlayerEngine(ctx, item.headers, settings) }
    val player = engine.player

    var isPlaying by remember { mutableStateOf(false) }
    var playbackState by remember { mutableIntStateOf(Player.STATE_IDLE) }
    var tracks by remember { mutableStateOf(Tracks.EMPTY) }
    var errorInfo by remember { mutableStateOf<ErrorInfo?>(null) }
    val recovery = remember { RecoveryPolicy() }
    var lastGoodPos by remember { mutableLongStateOf(item.startMs) }
    var recoveryAnchor by remember { mutableLongStateOf(0L) }
    var notice by remember { mutableStateOf<String?>(null) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var bufferedMs by remember { mutableLongStateOf(0L) }
    var speed by remember { mutableFloatStateOf(settings.defaultSpeed) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    var panel by remember { mutableStateOf<Panel?>(null) }
    var rotation by remember { mutableIntStateOf(0) }
    var seekLabel by remember { mutableStateOf<String?>(null) }
    var seekStamp by remember { mutableIntStateOf(0) }
    var volume by remember { mutableStateOf<Float?>(null) }
    var volStamp by remember { mutableIntStateOf(0) }
    var hasNext by remember { mutableStateOf(false) }
    var hasPrev by remember { mutableStateOf(false) }
    var videoDecoder by remember { mutableStateOf<String?>(null) }
    var audioDecoder by remember { mutableStateOf<String?>(null) }
    var subtitleMessage by remember { mutableStateOf<String?>(null) }
    var finished by remember { mutableStateOf(false) }

    val settingsState by rememberUpdatedState(settings)
    val hasNextState by rememberUpdatedState(hasNext)
    val onNextState by rememberUpdatedState(onNext)
    val onExitState by rememberUpdatedState(onExit)

    val rootFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    val panelFocus = remember { FocusRequester() }
    val handler = remember { Handler(Looper.getMainLooper()) }
    val subViewRef = remember { arrayOfNulls<SubtitleView>(1) }
    val audio = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val isTv = remember { ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) }
    val activity = remember { ctx.findActivity() }
    var brightness by remember { mutableFloatStateOf(1f) }
    var levelsTick by remember { mutableIntStateOf(0) }

    // Phones/tablets: real window brightness. TVs ignore it, so there the picture is dimmed with an overlay.
    LaunchedEffect(brightness) {
        if (!isTv) activity?.window?.let { w ->
            val lp = w.attributes
            lp.screenBrightness = if (brightness >= 0.999f) WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE else brightness
            w.attributes = lp
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            if (!isTv) activity?.window?.let { w ->
                val lp = w.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                w.attributes = lp
            }
        }
    }
    val volumePercent = remember(levelsTick, volStamp) {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        if (audio.isStreamMute(AudioManager.STREAM_MUSIC)) 0 else audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max
    }

    fun persist() {
        if (item.videoId < 0) return
        val dur = player.duration
        val pos = player.currentPosition
        vm.savePosition(item.videoId, if (dur > 0 && pos > dur - 10_000) 0L else pos)
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlaybackStateChanged(state: Int) {
                playbackState = state
                if (state == Player.STATE_ENDED && !finished) {
                    finished = true
                    vm.savePosition(item.videoId, 0L)
                    val goNext = when (settingsState.repeatMode) {
                        RepeatPlayMode.ALL, RepeatPlayMode.SHUFFLE -> true
                        else -> settingsState.autoPlayNext && hasNextState
                    }
                    if (goNext) onNextState() else onExitState()
                }
            }
            override fun onTracksChanged(t: Tracks) {
                tracks = t
                val audioGroups = t.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                val videoGroups = t.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
                notice = when {
                    videoGroups.isNotEmpty() && videoGroups.none { it.isSupported(false) } ->
                        "Video codec is not supported by this device's decoders"
                    audioGroups.isNotEmpty() && audioGroups.none { it.isSupported(false) } ->
                        "Audio codec is not supported: playing without sound"
                    else -> null
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                val http = (error.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
                val info = ErrorMapper.map(error.errorCode, http)
                AppLog.e("Player", "${info.category} ${error.errorCodeName} at ${lastGoodPos / 1000}s")
                if (recovery.shouldAutoRetry(info)) {
                    val wait = recovery.onAttempt()
                    recoveryAnchor = lastGoodPos
                    notice = "Problem while playing, retrying (${recovery.attempts}/2)…"
                    scope.launch {
                        delay(wait)
                        player.seekTo(lastGoodPos)
                        player.prepare()
                        player.play()
                    }
                } else {
                    errorInfo = info
                }
            }
            override fun onCues(cueGroup: androidx.media3.common.text.CueGroup) {
                handler.removeCallbacksAndMessages(null)
                val delayMs = settingsState.subtitleDelayMs
                val cues = cueGroup.cues
                if (delayMs <= 0) subViewRef[0]?.setCues(cues)
                else handler.postDelayed({ subViewRef[0]?.setCues(cues) }, delayMs)
            }
        }
        val analytics = object : AnalyticsListener {
            override fun onVideoDecoderInitialized(eventTime: AnalyticsListener.EventTime, decoderName: String, initializedTimestampMs: Long, initializationDurationMs: Long) {
                videoDecoder = decoderName
                AppLog.i("Player", "Video decoder: $decoderName")
            }
            override fun onAudioDecoderInitialized(eventTime: AnalyticsListener.EventTime, decoderName: String, initializedTimestampMs: Long, initializationDurationMs: Long) {
                audioDecoder = decoderName
                AppLog.i("Player", "Audio decoder: $decoderName")
            }
        }
        player.addListener(listener)
        player.addAnalyticsListener(analytics)
        onDispose {
            handler.removeCallbacksAndMessages(null)
            if (!finished) persist()
            player.removeListener(listener)
            engine.release()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) { player.pause(); persist() } }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(Unit) {
        engine.load(item, item.startMs)
        player.setPlaybackSpeed(settings.defaultSpeed)
    }
    LaunchedEffect(item.videoId, settings.repeatMode) {
        hasNext = item.videoId >= 0 && vm.nextFor(item.videoId, settings.repeatMode) != null
        hasPrev = item.videoId >= 0 && vm.previousOf(item.videoId) != null
    }
    LaunchedEffect(settings.repeatMode) {
        player.repeatMode = if (settings.repeatMode == RepeatPlayMode.ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    // Only touch UI state while controls are visible (keeps playback smooth on weak TV boxes).
    LaunchedEffect(player, controlsVisible) {
        var lastSaved = player.currentPosition
        while (true) {
            if (controlsVisible) {
                positionMs = player.currentPosition
                durationMs = player.duration.coerceAtLeast(0L)
                bufferedMs = player.bufferedPosition
            }
            val pos = player.currentPosition
            if (player.isPlaying) {
                lastGoodPos = pos
                if (recovery.attempts > 0 && pos - recoveryAnchor > 15_000) recovery.onStable()
            }
            if (player.isPlaying && item.videoId >= 0 && abs(pos - lastSaved) >= 5000) {
                lastSaved = pos
                persist()
            }
            delay(if (controlsVisible) 250L else 1000L)
        }
    }

    // Auto-hide controls
    LaunchedEffect(controlsVisible, interaction, isPlaying, panel) {
        if (controlsVisible && isPlaying && panel == null) {
            delay(4500)
            controlsVisible = false
        }
    }
    // Focus management
    LaunchedEffect(controlsVisible, panel) {
        delay(80)
        runCatching {
            when {
                panel != null -> panelFocus.requestFocus()
                controlsVisible -> playFocus.requestFocus()
                else -> rootFocus.requestFocus()
            }
        }
    }
    LaunchedEffect(seekStamp) { if (seekLabel != null) { delay(900); seekLabel = null } }
    LaunchedEffect(volStamp) { if (volume != null) { delay(1200); volume = null } }
    LaunchedEffect(subtitleMessage) { if (subtitleMessage != null) { delay(3500); subtitleMessage = null } }

    fun poke() { interaction++ }
    fun showControls() { controlsVisible = true; poke() }
    fun togglePlay() { if (player.isPlaying) player.pause() else player.play(); showControls() }
    fun seekBy(deltaMs: Long) {
        val dur = player.duration
        val upper = if (dur > 0) dur else Long.MAX_VALUE
        val target = (player.currentPosition + deltaMs).coerceIn(0L, upper)
        player.seekTo(target)
        positionMs = target
        seekLabel = (if (deltaMs >= 0) "+" else "-") + (abs(deltaMs) / 1000) + "s    " + fmtDuration(target)
        seekStamp++
        poke()
    }
    fun showVolume() {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        volume = if (audio.isStreamMute(AudioManager.STREAM_MUSIC)) 0f else audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
        volStamp++
    }
    fun changeVolume(dir: Int) {
        val flag = if (dir == 0) AudioManager.ADJUST_TOGGLE_MUTE else if (dir > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, flag, 0)
        levelsTick++
        poke()
    }
    fun changeBrightness(dir: Int) {
        brightness = if (dir == 0) 1f else (brightness + dir * 0.1f).coerceIn(0.1f, 1f)
        levelsTick++
        poke()
    }
    fun selectTrack(t: TrackItem) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(t.group.type, false)
            .setOverrideForType(TrackSelectionOverride(t.group.mediaTrackGroup, t.index))
            .build()
    }
    fun disableSubtitles() {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
    }

    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = try {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (e: Exception) { null } ?: uri.lastPathSegment.orEmpty()
        if (!engine.addSubtitle(uri, name)) subtitleMessage = "Unsupported subtitle file. Use SRT, ASS, SSA, VTT or TTML."
        else {
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).build()
            subtitleMessage = "Loaded $name"
        }
    }
    val launchSubtitlePicker = {
        try { subtitlePicker.launch(arrayOf("*/*")) } catch (e: Exception) { subtitleMessage = "No file picker available on this device." }
    }

    val onKey: (KeyEvent) -> Boolean = handler@{ e ->
        if (e.type != KeyEventType.KeyDown) return@handler false
        if (errorInfo != null) return@handler false
        val skip = settings.skipSeconds * 1000L
        when (e.nativeKeyEvent.keyCode) {
            AKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, AKeyEvent.KEYCODE_HEADSETHOOK -> { togglePlay(); return@handler true }
            AKeyEvent.KEYCODE_MEDIA_PLAY -> { player.play(); showControls(); return@handler true }
            AKeyEvent.KEYCODE_MEDIA_PAUSE -> { player.pause(); showControls(); return@handler true }
            AKeyEvent.KEYCODE_MEDIA_FAST_FORWARD, AKeyEvent.KEYCODE_MEDIA_STEP_FORWARD -> { seekBy(skip); return@handler true }
            AKeyEvent.KEYCODE_MEDIA_REWIND, AKeyEvent.KEYCODE_MEDIA_STEP_BACKWARD -> { seekBy(-skip); return@handler true }
            AKeyEvent.KEYCODE_MEDIA_NEXT -> { if (hasNext) onNext(); return@handler true }
            AKeyEvent.KEYCODE_MEDIA_PREVIOUS -> { if (hasPrev) onPrev(); return@handler true }
            AKeyEvent.KEYCODE_VOLUME_UP -> { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0); showVolume(); return@handler true }
            AKeyEvent.KEYCODE_VOLUME_DOWN -> { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0); showVolume(); return@handler true }
            AKeyEvent.KEYCODE_VOLUME_MUTE -> { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, 0); showVolume(); return@handler true }
        }
        if (panel != null) return@handler false
        if (controlsVisible) { poke(); return@handler false }
        when (e.nativeKeyEvent.keyCode) {
            AKeyEvent.KEYCODE_DPAD_CENTER, AKeyEvent.KEYCODE_ENTER, AKeyEvent.KEYCODE_NUMPAD_ENTER -> { togglePlay(); true }
            AKeyEvent.KEYCODE_DPAD_LEFT -> { seekBy(-skip); true }
            AKeyEvent.KEYCODE_DPAD_RIGHT -> { seekBy(skip); true }
            AKeyEvent.KEYCODE_DPAD_UP, AKeyEvent.KEYCODE_DPAD_DOWN -> { showControls(); true }
            else -> false
        }
    }

    BackHandler {
        when {
            errorInfo != null -> onExit()
            panel != null -> panel = null
            controlsVisible -> controlsVisible = false
            else -> onExit()
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .focusRequester(rootFocus)
            .onPreviewKeyEvent(onKey)
            .focusable()
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                rotationZ = rotation.toFloat()
                val sc = if (rotation % 180 != 0) size.height / size.width else 1f
                scaleX = sc; scaleY = sc
            }
        ) {
            AndroidView(
                factory = { c ->
                    PlayerView(c).also { pv ->
                        pv.useController = false
                        pv.keepScreenOn = true
                        pv.isFocusable = false
                        pv.setShutterBackgroundColor(android.graphics.Color.BLACK)
                        pv.subtitleView?.visibility = View.GONE
                        pv.player = player
                    }
                },
                update = { pv ->
                    pv.resizeMode = when (settings.aspectMode) {
                        AspectMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        AspectMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        AspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        AndroidView(
            factory = { c ->
                SubtitleView(c).also {
                    it.isFocusable = false
                    it.setApplyEmbeddedStyles(false)
                    it.setApplyEmbeddedFontSizes(false)
                    subViewRef[0] = it
                }
            },
            update = { v ->
                v.setStyle(
                    CaptionStyleCompat(
                        settings.subtitleColor.toInt(), settings.subtitleBackground.toInt(),
                        android.graphics.Color.TRANSPARENT, (if (settings.subtitleOutline) CaptionStyleCompat.EDGE_TYPE_OUTLINE else CaptionStyleCompat.EDGE_TYPE_NONE), android.graphics.Color.BLACK, null,
                    )
                )
                v.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, settings.subtitleSizeSp.toFloat())
                v.setBottomPaddingFraction(settings.subtitlePosition)
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Audio-only files (music, audio-only WebM): flowing wave driven by the real sound level.
        val audioOnly = tracks.groups.any { it.type == C.TRACK_TYPE_AUDIO } && tracks.groups.none { it.type == C.TRACK_TYPE_VIDEO }
        if (audioOnly && errorInfo == null) {
            AudioWave({ engine.audioLevel() }, isPlaying, item.title, Modifier.fillMaxSize())
        }
        // TV brightness: software dimming of the picture (controls stay bright).
        if (isTv && brightness < 0.999f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = ((1f - brightness) * 0.85f).coerceIn(0f, 0.85f))))
        }

        if ((playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_IDLE) && errorInfo == null) {
            LoadingSpinner(Modifier.align(Alignment.Center))
        }

        // Banner for notices (unsupported codec etc.)
        (notice ?: subtitleMessage)?.let { msg ->
            Text(
                msg, color = Color.White, fontSize = 16.sp,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 24.dp).clip(RoundedCornerShape(50)).background(Color(0xCC8A1C1C)).padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }

        // Seek preview
        AnimatedVisibility(seekLabel != null, Modifier.align(Alignment.Center), enter = fadeIn(), exit = fadeOut()) {
            Text(
                seekLabel ?: "", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(Color(0xAA000000)).padding(horizontal = 28.dp, vertical = 16.dp),
            )
        }

        // Volume
        AnimatedVisibility(volume != null, Modifier.align(Alignment.TopEnd).padding(32.dp), enter = fadeIn(), exit = fadeOut()) {
            val accent = LocalAccent.current
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(Color(0xCC0B0F1A)).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Volume", color = Color.White, fontSize = 16.sp)
                Box(Modifier.width(160.dp).height(8.dp).clip(RoundedCornerShape(50)).background(Color(0x44FFFFFF))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(volume ?: 0f).background(accent))
                }
            }
        }

        // Controls
        AnimatedVisibility(controlsVisible && errorInfo == null, enter = fadeIn(), exit = fadeOut()) {
            ControlsOverlay(
                title = item.title,
                positionMs = positionMs, durationMs = durationMs, bufferedMs = bufferedMs,
                isPlaying = isPlaying, speed = speed, aspect = settings.aspectMode, skipSec = settings.skipSeconds,
                hasNext = hasNext, hasPrev = hasPrev, repeatLabel = settings.repeatMode.label, playFocus = playFocus,
                onTogglePlay = { togglePlay() },
                onSeek = { dir -> seekBy(dir * settings.skipSeconds * 1000L) },
                onNext = onNext,
                onPrev = onPrev,
                onRepeat = { vm.updateSettings { st -> st.copy(repeatMode = RepeatPlayMode.values().let { v -> v[(st.repeatMode.ordinal + 1) % v.size] }) } },
                onPanel = { panel = it },
                onRotate = { rotation = (rotation + 90) % 360; poke() },
            )
        }

        // Side panel
        AnimatedVisibility(
            panel != null && errorInfo == null, Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally { it } + fadeIn(), exit = slideOutHorizontally { it } + fadeOut(),
        ) {
            val p = panel ?: Panel.SPEED
            val info = if (p == Panel.INFO) buildInfo(item, durationMs, player.videoFormat, player.audioFormat, videoDecoder, audioDecoder) else emptyList()
            SidePanel(
                panel = p, tracks = tracks, speed = speed, settings = settings, info = info, firstFocus = panelFocus,
                onSpeed = { speed = it; player.setPlaybackSpeed(it) },
                onAspect = { m -> vm.updateSettings { it.copy(aspectMode = m) } },
                onSelect = { selectTrack(it) },
                onSubsOff = { disableSubtitles() },
                onLoadSub = { launchSubtitlePicker() },
                onSettings = { t -> vm.updateSettings(t) },
                onClose = { panel = null },
                volumePercent = volumePercent,
                brightnessPercent = (brightness * 100).toInt(),
                onVolume = { changeVolume(it) },
                onBrightness = { changeBrightness(it) },
            )
        }

        // Error overlay
        errorInfo?.let { info ->
            val fr = remember { FocusRequester() }
            LaunchedEffect(info) { delay(100); runCatching { fr.requestFocus() } }
            Box(Modifier.fillMaxSize().background(Color(0xDD000000)), contentAlignment = Alignment.Center) {
                Column(Modifier.width(660.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(info.title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text(info.explanation, color = Color(0xFFFFB4AB), fontSize = 18.sp, textAlign = TextAlign.Center)
                    Text(info.suggestion, color = Color(0xFFC8CEDC), fontSize = 16.sp, textAlign = TextAlign.Center)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (info.canRetry) PillButton("Retry", { errorInfo = null; player.seekTo(lastGoodPos); player.prepare(); player.play() }, focusRequester = fr)
                        if (hasNext) PillButton("Next video", { onNext() }, focusRequester = if (!info.canRetry) fr else null)
                        PillButton("Back", { onExit() }, focusRequester = if (!info.canRetry && !hasNext) fr else null)
                    }
                }
            }
        }
    }
}

private fun buildInfo(item: PlayItem, durationMs: Long, vf: Format?, af: Format?, vDec: String?, aDec: String?): List<String> {
    fun decoderKind(n: String?) = when {
        n == null -> ""
        n.startsWith("OMX.google.") || n.startsWith("c2.android.") -> "software ($n)"
        else -> "hardware ($n)"
    }
    return buildList {
        add("Title: ${item.title}")
        if (item.sizeBytes > 0) add("Size: ${fmtSize(item.sizeBytes)}")
        if (durationMs > 0) add("Duration: ${fmtDuration(durationMs)}")
        if (vf != null) {
            val fps = if (vf.frameRate > 0) String.format(Locale.US, " @ %.2f fps", vf.frameRate) else ""
            val br = if (vf.bitrate > 0) String.format(Locale.US, ", %.1f Mbps", vf.bitrate / 1_000_000.0) else ""
            add("Video: ${codecName(vf.sampleMimeType) ?: "unknown"} ${vf.width}x${vf.height}$fps$br")
            if (vDec != null) add("Video decoder: ${decoderKind(vDec)}")
        } else add("Video: none")
        if (af != null) {
            val ch = if (af.channelCount > 0) ", ${af.channelCount} ch" else ""
            val sr = if (af.sampleRate > 0) ", ${af.sampleRate / 1000.0} kHz" else ""
            add("Audio: ${codecName(af.sampleMimeType) ?: "unknown"}$ch$sr")
            if (aDec != null) add("Audio decoder: ${decoderKind(aDec)}")
        } else add("Audio: none")
    }
}

@Composable
private fun ControlsOverlay(
    title: String,
    positionMs: Long, durationMs: Long, bufferedMs: Long,
    isPlaying: Boolean, speed: Float, aspect: AspectMode, skipSec: Int,
    hasNext: Boolean, hasPrev: Boolean, repeatLabel: String, playFocus: FocusRequester,
    onTogglePlay: () -> Unit,
    onSeek: (Int) -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onRepeat: () -> Unit,
    onPanel: (Panel) -> Unit,
    onRotate: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(140.dp).background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent))))
        Text(
            title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 48.dp, vertical = 28.dp),
        )
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEE000000))))
                .padding(horizontal = 48.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(fmtDuration(positionMs), color = Color.White, fontSize = 16.sp)
                SeekBar(positionMs, durationMs, bufferedMs, onSeek, Modifier.weight(1f))
                Text(fmtDuration(durationMs), color = Color.White, fontSize = 16.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                if (hasPrev) IconPill(AppIcon.PREV, onPrev, description = "Previous video")
                IconPill(AppIcon.REWIND, { onSeek(-1) }, description = "Rewind $skipSec seconds", label = "$skipSec")
                IconPill(
                    if (isPlaying) AppIcon.PAUSE else AppIcon.PLAY, onTogglePlay,
                    description = if (isPlaying) "Pause" else "Play", focusRequester = playFocus, size = 38.dp,
                )
                IconPill(AppIcon.FORWARD, { onSeek(1) }, description = "Forward $skipSec seconds", label = "$skipSec")
                if (hasNext) IconPill(AppIcon.NEXT, onNext, description = "Next video")
                val repeatIcon = when (repeatLabel) { "One" -> AppIcon.REPEAT_ONE; "Shuffle" -> AppIcon.SHUFFLE; else -> AppIcon.REPEAT }
                IconPill(repeatIcon, onRepeat, description = "Repeat mode: $repeatLabel", selected = repeatLabel != "Off", dim = repeatLabel == "Off")
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
                IconPill(AppIcon.SPEED, { onPanel(Panel.SPEED) }, description = "Playback speed", label = "${speed}x")
                IconPill(AppIcon.ASPECT, { onPanel(Panel.ASPECT) }, description = "Aspect ratio: ${aspect.label}")
                IconPill(AppIcon.AUDIO_TRACK, { onPanel(Panel.AUDIO) }, description = "Audio track")
                IconPill(AppIcon.SUBTITLES, { onPanel(Panel.SUBS) }, description = "Subtitles")
                IconPill(AppIcon.VOLUME, { onPanel(Panel.VOLUME) }, description = "Volume")
                IconPill(AppIcon.BRIGHTNESS, { onPanel(Panel.BRIGHTNESS) }, description = "Brightness")
                IconPill(AppIcon.INFO, { onPanel(Panel.INFO) }, description = "Video information")
                IconPill(AppIcon.ROTATE, onRotate, description = "Rotate")
            }
        }
    }
}

@Composable
private fun SeekBar(position: Long, duration: Long, buffered: Long, onSeek: (Int) -> Unit, modifier: Modifier = Modifier) {
    val accent = LocalAccent.current
    var focused by remember { mutableStateOf(false) }
    val h by animateDpAsState(if (focused) 12.dp else 6.dp, label = "seekHeight")
    val frac = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val bfrac = if (duration > 0) (buffered.toFloat() / duration).coerceIn(0f, 1f) else 0f
    Box(
        modifier.height(28.dp)
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) false
                else when (e.nativeKeyEvent.keyCode) {
                    AKeyEvent.KEYCODE_DPAD_LEFT -> { onSeek(-1); true }
                    AKeyEvent.KEYCODE_DPAD_RIGHT -> { onSeek(1); true }
                    else -> false
                }
            }
            .focusable(),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(50)).background(Color(0x44FFFFFF))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(bfrac).background(Color(0x55FFFFFF)))
            Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(accent))
        }
    }
}

@Composable
private fun PanelItem(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, dim: Boolean = false) {
    val accent = LocalAccent.current
    FocusSurface(onClick, modifier.fillMaxWidth(), focusedScale = 1.03f, shape = RoundedCornerShape(50)) {
        Row(Modifier.padding(horizontal = 26.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, color = if (selected) accent else if (dim) Color(0xFF8890A4) else Color.White, fontSize = 17.sp, modifier = Modifier.weight(1f))
            if (selected) Text("•", color = accent, fontSize = 20.sp)
        }
    }
}

@Composable
private fun StepperRow(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit, focus: FocusRequester? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Color(0xFFA0A8BC), fontSize = 13.sp)
            Text(value, color = Color.White, fontSize = 17.sp)
        }
        PillButton("-", onMinus, focusRequester = focus)
        PillButton("+", onPlus)
    }
}

@Composable
private fun SidePanel(
    panel: Panel,
    tracks: Tracks,
    speed: Float,
    settings: AppSettings,
    info: List<String>,
    firstFocus: FocusRequester,
    onSpeed: (Float) -> Unit,
    onAspect: (AspectMode) -> Unit,
    onSelect: (TrackItem) -> Unit,
    onSubsOff: () -> Unit,
    onLoadSub: () -> Unit,
    onSettings: ((AppSettings) -> AppSettings) -> Unit,
    onClose: () -> Unit,
    volumePercent: Int,
    brightnessPercent: Int,
    onVolume: (Int) -> Unit,
    onBrightness: (Int) -> Unit,
) {
    val first = Modifier.focusRequester(firstFocus)
    val title = when (panel) {
        Panel.SPEED -> "Playback speed"
        Panel.ASPECT -> "Aspect ratio"
        Panel.AUDIO -> "Audio track"
        Panel.SUBS -> "Subtitles"
        Panel.INFO -> "Video information"
        Panel.VOLUME -> "Volume"
        Panel.BRIGHTNESS -> "Brightness"
    }
    Column(
        Modifier.fillMaxHeight().width(460.dp)
            .background(Brush.horizontalGradient(listOf(Color(0xE60B0F1A), Color(0xF5080B14))))
            .padding(24.dp),
    ) {
        Text(title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 14.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (panel) {
                Panel.SPEED -> itemsIndexed(Presets.speeds) { i, s ->
                    PanelItem("${s}x" + if (s == 1.0f) "  (normal)" else "", s == speed, { onSpeed(s) }, if (i == 0) first else Modifier)
                }
                Panel.ASPECT -> itemsIndexed(AspectMode.values().toList()) { i, m ->
                    PanelItem(m.label, m == settings.aspectMode, { onAspect(m) }, if (i == 0) first else Modifier)
                }
                Panel.AUDIO -> {
                    val list = trackItems(tracks, C.TRACK_TYPE_AUDIO)
                    if (list.isEmpty()) {
                        item { PanelItem("Close", false, onClose, first) }
                        item { Text("No audio tracks in this file", color = Color(0xFF8890A4), fontSize = 16.sp, modifier = Modifier.padding(8.dp)) }
                    } else itemsIndexed(list) { i, t -> PanelItem(t.label, t.selected, { onSelect(t) }, if (i == 0) first else Modifier, dim = !t.supported) }
                }
                Panel.SUBS -> {
                    val list = trackItems(tracks, C.TRACK_TYPE_TEXT)
                    item { PanelItem("Off", list.none { it.selected }, onSubsOff, first) }
                    items(list) { t -> PanelItem(t.label, t.selected, { onSelect(t) }, dim = !t.supported) }
                    item { PanelItem("Load subtitle file…", false, onLoadSub) }
                    item {
                        StepperRow(
                            "Delay (later)", "+${settings.subtitleDelayMs / 1000.0}s",
                            { onSettings { it.copy(subtitleDelayMs = (it.subtitleDelayMs - 500).coerceAtLeast(0)) } },
                            { onSettings { it.copy(subtitleDelayMs = (it.subtitleDelayMs + 500).coerceAtMost(10_000)) } },
                        )
                    }
                    item {
                        StepperRow(
                            "Size", "${settings.subtitleSizeSp} sp",
                            { onSettings { it.copy(subtitleSizeSp = (it.subtitleSizeSp - 2).coerceAtLeast(12)) } },
                            { onSettings { it.copy(subtitleSizeSp = (it.subtitleSizeSp + 2).coerceAtMost(64)) } },
                        )
                    }
                    item {
                        val cur = Presets.subtitleColors.firstOrNull { it.second == settings.subtitleColor }?.first ?: "Custom"
                        PanelItem("Color: $cur", false, { onSettings { st -> st.copy(subtitleColor = Presets.subtitleColors.map { it.second }.let { l -> l[(l.indexOf(st.subtitleColor) + 1) % l.size] }) } })
                    }
                    item {
                        val cur = Presets.subtitleBackgrounds.firstOrNull { it.second == settings.subtitleBackground }?.first ?: "Custom"
                        PanelItem("Background: $cur", false, { onSettings { st -> st.copy(subtitleBackground = Presets.subtitleBackgrounds.map { it.second }.let { l -> l[(l.indexOf(st.subtitleBackground) + 1) % l.size] }) } })
                    }
                    item {
                        val cur = Presets.subtitlePositions.firstOrNull { it.second == settings.subtitlePosition }?.first ?: "Custom"
                        PanelItem("Position: $cur", false, { onSettings { st -> st.copy(subtitlePosition = Presets.subtitlePositions.map { it.second }.let { l -> l[(l.indexOf(st.subtitlePosition) + 1) % l.size] }) } })
                    }
                    item { PanelItem("Outline: ${if (settings.subtitleOutline) "On" else "Off"}", false, { onSettings { st -> st.copy(subtitleOutline = !st.subtitleOutline) } }) }
                }
                Panel.VOLUME -> {
                    item { StepperRow("Volume", "$volumePercent%", { onVolume(-1) }, { onVolume(1) }, focus = firstFocus) }
                    item { PanelItem(if (volumePercent == 0) "Unmute" else "Mute", false, { onVolume(0) }) }
                }
                Panel.BRIGHTNESS -> {
                    item { StepperRow("Brightness", "$brightnessPercent%", { onBrightness(-1) }, { onBrightness(1) }, focus = firstFocus) }
                    item { PanelItem("Reset to 100%", false, { onBrightness(0) }) }
                    item { Text("On TVs this dims the picture with an overlay. Use the TV's own picture settings to change the backlight.", color = Color(0xFF8890A4), fontSize = 13.sp, modifier = Modifier.padding(8.dp)) }
                }
                Panel.INFO -> {
                    item { PanelItem("Close", false, onClose, first) }
                    items(info) { line -> Text(line, color = Color.White, fontSize = 17.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) }
                }
            }
        }
    }
}
