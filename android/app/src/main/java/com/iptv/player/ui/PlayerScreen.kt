package com.iptv.player.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.provider.OpenableColumns
import android.view.View
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.iptv.player.MainActivity
import com.iptv.player.MainViewModel
import com.iptv.player.PipState
import com.iptv.player.data.AppException
import com.iptv.player.data.Config
import com.iptv.player.data.Kind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(request: PlayRequest, vm: MainViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val mainActivity = activity as? MainActivity
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val lang = LocalLang.current

    val audioPref by vm.audioLang.collectAsStateWithLifecycle()
    val subtitlePref by vm.subtitleLang.collectAsStateWithLifecycle()
    val streamsById = remember(request) { request.items.associateBy { it.id } }

    val exo = remember {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(Config.USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
        ExoPlayer.Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(true))
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context, httpFactory)))
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    var tracks by remember { mutableStateOf(Tracks.EMPTY) }
    var title by remember { mutableStateOf(request.items[request.startIndex].name) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var controllerVisible by remember { mutableStateOf(true) }
    var showTracks by remember { mutableStateOf(false) }
    var pendingExternal by remember { mutableStateOf<String?>(null) }

    // Remember durations, since the previous item's duration is needed when moving between episodes
    val knownDurations = remember { HashMap<String, Long>() }

    /** Writes the resume position to the watch history (live streams are not recorded). */
    fun saveProgress() {
        val item = exo.currentMediaItem ?: return
        val stream = streamsById[item.mediaId] ?: return
        if (stream.kind == Kind.LIVE) return
        val duration = exo.duration
        if (duration == C.TIME_UNSET || duration <= 0L) return
        knownDurations[stream.id] = duration
        vm.recordProgress(stream, exo.currentPosition, duration)
    }

    // Load the queue and play
    DisposableEffect(exo) {
        val items = request.items.map { s ->
            MediaItem.Builder()
                .setUri(s.url)
                .setMediaId(s.id)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(s.name).build())
                .build()
        }
        val start = request.items[request.startIndex]
        val resume = if (start.kind != Kind.LIVE) vm.resumePosition(start.id) else 0L
        exo.setMediaItems(items, request.startIndex, if (resume > 0L) resume else C.TIME_UNSET)
        exo.prepare()
        exo.playWhenReady = true
        onDispose {
            saveProgress()
            exo.release()
        }
    }

    // Audio / subtitle language preferences from Settings
    LaunchedEffect(exo, audioPref, subtitlePref) {
        val builder = exo.trackSelectionParameters.buildUpon()
        builder.setPreferredAudioLanguage(audioPref.ifEmpty { null })
        if (subtitlePref == "off") {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setPreferredTextLanguage(subtitlePref)
            builder.setSelectUndeterminedTextLanguage(true)
        }
        exo.trackSelectionParameters = builder.build()
    }

    // Player events
    DisposableEffect(exo) {
        tracks = exo.currentTracks
        val listener = object : Player.Listener {
            override fun onTracksChanged(t: Tracks) {
                tracks = t
                val wanted = pendingExternal
                if (wanted != null) {
                    val option = trackOptions(t, C.TRACK_TYPE_TEXT, lang).firstOrNull { it.label.contains(wanted) }
                    if (option != null) {
                        selectTrack(exo, option)
                        pendingExternal = null
                    }
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                mediaItem?.mediaMetadata?.title?.toString()?.let { title = it }
                errorText = null
            }

            override fun onPlayerError(error: PlaybackException) {
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    exo.seekToDefaultPosition()
                    exo.prepare()
                } else {
                    errorText = describeError(error, lang)
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                // Save the previous item's position when moving to the next episode
                val old = oldPosition.mediaItem ?: return
                if (old.mediaId == newPosition.mediaItem?.mediaId) return
                val stream = streamsById[old.mediaId] ?: return
                val duration = knownDurations[stream.id] ?: return
                val position = if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) duration
                else oldPosition.positionMs
                vm.recordProgress(stream, position, duration)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                PipState.canEnter = isPlaying
                mainActivity?.updatePipParams()
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    PipState.setAspect(
                        (videoSize.width * videoSize.pixelWidthHeightRatio).toInt(),
                        videoSize.height,
                    )
                    mainActivity?.updatePipParams()
                }
            }
        }
        exo.addListener(listener)
        onDispose {
            exo.removeListener(listener)
            PipState.canEnter = false
            mainActivity?.updatePipParams()
        }
    }

    // Save the position regularly for movies
    LaunchedEffect(exo) {
        while (true) {
            delay(10_000)
            saveProgress()
        }
    }

    // Pause when the app goes to the background (keeps playing in PiP)
    DisposableEffect(lifecycleOwner, exo) {
        var wasPlaying = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    wasPlaying = exo.playWhenReady
                    exo.pause()
                    saveProgress()
                }
                Lifecycle.Event.ON_START -> if (wasPlaying) exo.play()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Full screen + landscape orientation
    DisposableEffect(activity) {
        val act = activity
        if (act == null) {
            onDispose { }
        } else {
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            onDispose {
                controller.show(WindowInsetsCompat.Type.systemBars())
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // Pick a subtitle file from the device
    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            showTracks = false
            scope.launch {
                try {
                    val (file, name) = withContext(Dispatchers.IO) { prepareSubtitleFile(context, uri) }
                    val mime = when (file.extension.lowercase()) {
                        "vtt" -> MimeTypes.TEXT_VTT
                        "ass", "ssa" -> MimeTypes.TEXT_SSA
                        else -> MimeTypes.APPLICATION_SUBRIP
                    }
                    val label = Strings.format(lang, "external_prefix", name)
                    val subtitle = MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(file))
                        .setMimeType(mime)
                        .setLabel(label)
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                        .build()
                    val current = exo.currentMediaItem
                    if (current != null) {
                        val index = exo.currentMediaItemIndex
                        val position = exo.currentPosition
                        pendingExternal = label
                        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            .build()
                        exo.replaceMediaItem(
                            index,
                            current.buildUpon().setSubtitleConfigurations(listOf(subtitle)).build(),
                        )
                        exo.seekTo(index, position)
                    }
                } catch (e: Exception) {
                    val message = if (e is AppException) Strings.format(lang, e.key, *e.args)
                    else Strings.get(lang, "sub_add_failed")
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = exo
                    useController = true
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                    controllerShowTimeoutMs = 4000
                    keepScreenOn = true
                    subtitleView?.setUserDefaultStyle()
                    subtitleView?.setUserDefaultTextSize()
                    setControllerVisibilityListener(
                        PlayerView.ControllerVisibilityListener { visibility ->
                            controllerVisible = visibility == View.VISIBLE
                        }
                    )
                    showController()
                }
            },
            update = { view -> view.useController = !PipState.inPip },
            onRelease = { view -> view.player = null },
        )

        AnimatedVisibility(
            visible = controllerVisible && !PipState.inPip,
            modifier = Modifier.align(Alignment.TopStart),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                    .windowInsetsPadding(WindowInsets.displayCutout)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("back"), tint = Color.White)
                }
                Text(
                    text = title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { showTracks = true }) {
                    Icon(Icons.Filled.Subtitles, contentDescription = t("audio_and_subs"), tint = Color.White)
                }
                IconButton(onClick = { mainActivity?.enterPip() }) {
                    Icon(Icons.Filled.PictureInPictureAlt, contentDescription = t("pip"), tint = Color.White)
                }
            }
        }

        val message = errorText
        if (message != null && !PipState.inPip) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color(0xCC000000), RoundedCornerShape(12.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(message, color = Color.White, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Button(onClick = {
                    errorText = null
                    exo.prepare()
                    exo.play()
                }) {
                    Text(t("retry"))
                }
            }
        }
    }

    if (showTracks) {
        TrackDialog(
            player = exo,
            tracks = tracks,
            onPickFile = { subtitlePicker.launch(arrayOf("*/*")) },
            onDismiss = { showTracks = false },
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Audio / subtitle selection
// ---------------------------------------------------------------------------------------------

private data class TrackOption(
    val group: Tracks.Group,
    val index: Int,
    val label: String,
    val selected: Boolean,
)

@OptIn(UnstableApi::class)
private fun trackOptions(tracks: Tracks, type: Int, lang: String): List<TrackOption> {
    val out = ArrayList<TrackOption>()
    for (group in tracks.groups) {
        if (group.type != type) continue
        for (i in 0 until group.length) {
            if (!group.isTrackSupported(i)) continue
            out.add(
                TrackOption(
                    group = group,
                    index = i,
                    label = trackLabel(group.getTrackFormat(i), out.size + 1, type, lang),
                    selected = group.isTrackSelected(i),
                )
            )
        }
    }
    // Number tracks that have the same name
    val counts = out.groupingBy { it.label }.eachCount()
    val seen = HashMap<String, Int>()
    return out.map { option ->
        if ((counts[option.label] ?: 0) > 1) {
            val n = (seen[option.label] ?: 0) + 1
            seen[option.label] = n
            option.copy(label = "${option.label} #$n")
        } else option
    }
}

private fun trackLabel(format: Format, number: Int, type: Int, lang: String): String {
    val language = languageName(format.language, lang)
    val label = format.label?.takeIf { it.isNotBlank() && !it.equals(language, ignoreCase = true) }
    val channels = if (type == C.TRACK_TYPE_AUDIO) {
        when (format.channelCount) {
            6 -> "5.1"
            8 -> "7.1"
            else -> null
        }
    } else null
    val text = listOfNotNull(language, label, channels).joinToString(" · ")
    return text.ifEmpty {
        Strings.format(lang, if (type == C.TRACK_TYPE_AUDIO) "audio_n" else "subtitle_n", number)
    }
}

private fun selectTrack(player: Player, option: TrackOption) {
    val type = option.group.type
    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
        .setTrackTypeDisabled(type, false)
        .setOverrideForType(TrackSelectionOverride(option.group.mediaTrackGroup, option.index))
        .build()
}

private fun disableSubtitles(player: Player) {
    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        .build()
}

@OptIn(UnstableApi::class)
@Composable
private fun TrackDialog(
    player: Player,
    tracks: Tracks,
    onPickFile: () -> Unit,
    onDismiss: () -> Unit,
) {
    val lang = LocalLang.current
    val audio = remember(tracks, lang) { trackOptions(tracks, C.TRACK_TYPE_AUDIO, lang) }
    val text = remember(tracks, lang) { trackOptions(tracks, C.TRACK_TYPE_TEXT, lang) }
    val subtitlesOff = text.none { it.selected }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("audio_and_subs")) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                item { SectionLabel(t("audio_language")) }
                if (audio.isEmpty()) item { Hint(t("no_audio_info")) }
                items(audio.size) { i ->
                    val option = audio[i]
                    OptionRow(option.label, option.selected) { selectTrack(player, option) }
                }

                item { SectionLabel(t("subtitles")) }
                item { OptionRow(t("off"), subtitlesOff) { disableSubtitles(player) } }
                if (text.isEmpty()) item { Hint(t("no_embedded_subs")) }
                items(text.size) { i ->
                    val option = text[i]
                    OptionRow(option.label, option.selected) { selectTrack(player, option) }
                }
                item {
                    TextButton(onClick = onPickFile) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(t("add_subtitle_file"))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(t("done")) } },
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
    )
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}

@Composable
private fun OptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

// ---------------------------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------------------------

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun describeError(e: PlaybackException, lang: String): String = when (e.errorCode) {
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
        Strings.get(lang, "play_net")

    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
        Strings.get(lang, "play_http")

    PlaybackException.ERROR_CODE_DECODING_FAILED,
    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
        Strings.get(lang, "play_decode")

    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ->
        Strings.get(lang, "play_format")

    else -> Strings.format(lang, "play_generic", e.errorCodeName)
}

/** Converts the chosen subtitle file to UTF-8 and writes it to the cache (Turkish .srt files are often Windows-1254). */
private fun prepareSubtitleFile(context: Context, uri: Uri): Pair<File, String> {
    val name = context.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        ?: uri.lastPathSegment
        ?: "altyazi.srt"
    val ext = name.substringAfterLast('.', "").lowercase()
    if (ext !in setOf("srt", "vtt", "ass", "ssa")) {
        throw AppException("sub_unsupported")
    }
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        ?: throw AppException("sub_unreadable")
    val out = File(context.cacheDir, "ext_sub_${System.currentTimeMillis()}.$ext")
    out.writeText(decodeText(bytes), Charsets.UTF_8)
    return out to name
}

private fun decodeText(bytes: ByteArray): String {
    if (bytes.size >= 2 &&
        ((bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) ||
            (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()))
    ) {
        return String(bytes, Charsets.UTF_16)
    }
    val data = if (bytes.size >= 3 &&
        bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
    ) bytes.copyOfRange(3, bytes.size) else bytes
    return try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(data))
            .toString()
    } catch (e: CharacterCodingException) {
        String(data, Charset.forName("windows-1254"))
    }
}
