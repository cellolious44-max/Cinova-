package com.example.ui.screens

import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.auth.findActivity
import com.example.data.model.CinovaFormatters
import com.example.data.model.PlaybackRequest
import com.example.data.model.SeriesEpisode
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaBorder
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceHigh
import com.example.ui.theme.CinovaGold
import com.example.ui.theme.CinovaGoldSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    request: PlaybackRequest,
    isSubscriptionValid: Boolean,
    onRenewSubscription: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var isFullscreen by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var showEpisodeSheet by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var playbackError by remember { mutableStateOf<String?>(null) }

    val mainTitle = when (request) {
        is PlaybackRequest.MoviePlayback -> request.movie.title
        is PlaybackRequest.SeriesMergedFile -> request.series.title
        is PlaybackRequest.SeriesPlaylist -> request.series.title
    }
    val episodesList: List<SeriesEpisode> = remember(request) {
        when (request) {
            is PlaybackRequest.MoviePlayback -> emptyList()
            is PlaybackRequest.SeriesMergedFile -> request.series.sortedEpisodes()
            is PlaybackRequest.SeriesPlaylist -> request.episodes
        }
    }
    val isSingleMergedFile = request is PlaybackRequest.SeriesMergedFile
    val isPlaylistMode = request is PlaybackRequest.SeriesPlaylist
    val hasStreamableSource = when (request) {
        is PlaybackRequest.MoviePlayback -> request.movie.videoUrl.isNotBlank()
        is PlaybackRequest.SeriesMergedFile -> request.series.mergedVideoUrl.isNotBlank()
        is PlaybackRequest.SeriesPlaylist -> request.episodes.any { it.videoUrl.isNotBlank() }
    }

    var currentEpisodeIndex by remember(request) {
        mutableIntStateOf(
            when (request) {
                is PlaybackRequest.MoviePlayback -> 0
                is PlaybackRequest.SeriesMergedFile -> {
                    val idx = request.series.sortedEpisodes().indexOfFirst { it.id == request.startEpisodeId }
                    if (idx >= 0) idx else 0
                }
                is PlaybackRequest.SeriesPlaylist -> request.startIndex.coerceIn(0, (request.episodes.size - 1).coerceAtLeast(0))
            }
        )
    }

    val exoPlayer = remember(request) {
        ExoPlayer.Builder(context).build().apply {
            when (request) {
                is PlaybackRequest.MoviePlayback -> {
                    if (request.movie.videoUrl.isNotBlank()) {
                        setMediaItem(MediaItem.fromUri(request.movie.videoUrl))
                        prepare()
                        playWhenReady = isSubscriptionValid
                    }
                }
                is PlaybackRequest.SeriesMergedFile -> {
                    if (request.series.mergedVideoUrl.isNotBlank()) {
                        setMediaItem(MediaItem.fromUri(request.series.mergedVideoUrl))
                        val startEp = request.series.sortedEpisodes().firstOrNull { it.id == request.startEpisodeId }
                        if (startEp != null && startEp.chapterStartMs > 0L) {
                            seekTo(startEp.chapterStartMs)
                        }
                        prepare()
                        playWhenReady = isSubscriptionValid
                    }
                }
                is PlaybackRequest.SeriesPlaylist -> {
                    val items = request.episodes.filter { it.videoUrl.isNotBlank() }.map { ep ->
                        MediaItem.fromUri(ep.videoUrl)
                    }
                    if (items.isNotEmpty()) {
                        val safeIdx = request.startIndex.coerceIn(0, items.lastIndex)
                        setMediaItems(items, safeIdx, 0L)
                        prepare()
                        playWhenReady = isSubscriptionValid
                    }
                }
            }
        }
    }

    LaunchedEffect(isSubscriptionValid) {
        if (!isSubscriptionValid) {
            exoPlayer.pause()
            exoPlayer.playWhenReady = false
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    playbackError = null
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (isPlaylistMode) {
                    currentEpisodeIndex = exoPlayer.currentMediaItemIndex.coerceIn(0, (episodesList.size - 1).coerceAtLeast(0))
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playbackError = "Unable to stream this video right now. Verify the uploaded video or network connection."
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(exoPlayer, isPlaying, isSingleMergedFile, episodesList) {
        while (true) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            positionMs = pos
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            if (isSingleMergedFile && episodesList.isNotEmpty()) {
                val activeIdx = episodesList.indexOfLast { pos >= it.chapterStartMs }.coerceAtLeast(0)
                if (activeIdx != currentEpisodeIndex) currentEpisodeIndex = activeIdx
            }
            delay(500L)
        }
    }

    val subtitleText = when (request) {
        is PlaybackRequest.MoviePlayback -> "${request.movie.releaseYear} • ${request.movie.genre} • ${request.movie.duration}"
        is PlaybackRequest.SeriesMergedFile -> {
            val ep = episodesList.getOrNull(currentEpisodeIndex)
            if (ep != null) "Merged • ${ep.codeLabel()} — ${ep.title}" else "Full Merged Series"
        }
        is PlaybackRequest.SeriesPlaylist -> {
            val ep = episodesList.getOrNull(currentEpisodeIndex)
            val prefix = if (request.mergedMode) "Merged Stream • " else ""
            if (ep != null) "$prefix${ep.codeLabel()} — ${ep.title}" else request.series.summaryLabel()
        }
    }

    BackHandler {
        when {
            showEpisodeSheet -> showEpisodeSheet = false
            isFullscreen -> {
                isFullscreen = false
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            else -> onBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { controlsVisible = !controlsVisible }
    ) {
        if (!isSubscriptionValid) {
            Column(
                modifier = Modifier.fillMaxSize().background(CinemaBlack).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(64.dp))
                Spacer(modifier = Modifier.height(16.dp))
                Text(stringResource(R.string.msg_subscription_expired), style = MaterialTheme.typography.headlineMedium, color = TextPrimary, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Your active plan has ended or been canceled. Renew to continue watching \"$mainTitle\".",
                    style = MaterialTheme.typography.bodyMedium, color = TextSecondary, textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onRenewSubscription,
                    colors = ButtonDefaults.buttonColors(containerColor = CinovaGold, contentColor = Color(0xFF140D00)),
                    modifier = Modifier.height(50.dp).testTag("renew_subscription_button")
                ) { Text(stringResource(R.string.cta_renew_subscription), fontWeight = FontWeight.Bold) }
                Spacer(modifier = Modifier.height(12.dp))
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextSecondary)
                }
            }
            return@Box
        }

        if (!hasStreamableSource) {
            Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(56.dp))
                Spacer(modifier = Modifier.height(16.dp))
                Text("Stream Unavailable", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "The administrator hasn't uploaded a playable video file for this title yet.",
                    style = MaterialTheme.typography.bodyMedium, color = TextSecondary, textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = CinovaGold, contentColor = Color(0xFF140D00))) {
                    Text("Go Back")
                }
            }
            return@Box
        }

        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering && playbackError == null) {
            CircularProgressIndicator(color = CinovaGold, modifier = Modifier.align(Alignment.Center).size(48.dp))
        }

        if (playbackError != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.85f),
                modifier = Modifier.align(Alignment.Center).padding(24.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(36.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(playbackError!!, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, textAlign = TextAlign.Center)
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            playbackError = null
                            exoPlayer.prepare()
                            exoPlayer.play()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CinovaGold, contentColor = Color(0xFF140D00))
                    ) { Text("Retry Stream") }
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.72f),
                            0.35f to Color.Transparent,
                            0.65f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.84f)
                        )
                    )
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("player_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close player", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mainTitle, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(subtitleText, style = MaterialTheme.typography.bodySmall, color = CinovaGoldSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (episodesList.isNotEmpty()) {
                        IconButton(
                            onClick = { showEpisodeSheet = true },
                            modifier = Modifier.testTag("player_episodes_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Seasons and episodes", tint = Color.White)
                        }
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (episodesList.size > 1 && isPlaylistMode) {
                        IconButton(
                            onClick = { if (exoPlayer.hasPreviousMediaItem()) exoPlayer.seekToPreviousMediaItem() },
                            enabled = currentEpisodeIndex > 0,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Previous episode", tint = if (currentEpisodeIndex > 0) Color.White else Color.White.copy(alpha = 0.35f), modifier = Modifier.size(30.dp))
                        }
                    }
                    IconButton(
                        onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                        modifier = Modifier.size(52.dp).testTag("player_rewind_button")
                    ) {
                        Icon(Icons.Outlined.Replay10, contentDescription = "Rewind 10 seconds", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .background(CinovaGold)
                            .clickable { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() }
                            .testTag("player_play_pause_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color(0xFF140D00),
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            val maxDur = exoPlayer.duration.coerceAtLeast(0L)
                            exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(maxDur))
                        },
                        modifier = Modifier.size(52.dp).testTag("player_forward_button")
                    ) {
                        Icon(Icons.Outlined.Forward10, contentDescription = "Forward 10 seconds", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                    if (episodesList.size > 1 && isPlaylistMode) {
                        IconButton(
                            onClick = { if (exoPlayer.hasNextMediaItem()) exoPlayer.seekToNextMediaItem() },
                            enabled = currentEpisodeIndex < episodesList.lastIndex,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Next episode", tint = if (currentEpisodeIndex < episodesList.lastIndex) Color.White else Color.White.copy(alpha = 0.35f), modifier = Modifier.size(30.dp))
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
                    Slider(
                        value = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                        onValueChange = { frac -> if (durationMs > 0L) exoPlayer.seekTo((frac * durationMs).toLong()) },
                        colors = SliderDefaults.colors(
                            thumbColor = CinovaGold,
                            activeTrackColor = CinovaGold,
                            inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("player_seekbar")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${CinovaFormatters.formatDurationMs(positionMs)} / ${CinovaFormatters.formatDurationMs(durationMs)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = Color.White
                        )
                        Row {
                            IconButton(
                                onClick = {
                                    isMuted = !isMuted
                                    exoPlayer.volume = if (isMuted) 0f else 1f
                                },
                                modifier = Modifier.testTag("player_mute_button")
                            ) {
                                Icon(
                                    imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = if (isMuted) "Unmute" else "Mute",
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    isFullscreen = !isFullscreen
                                    activity?.requestedOrientation = if (isFullscreen) {
                                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                    } else {
                                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                    }
                                },
                                modifier = Modifier.testTag("player_fullscreen_button")
                            ) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                    contentDescription = if (isFullscreen) "Exit fullscreen" else "Fullscreen",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showEpisodeSheet && episodesList.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable { showEpisodeSheet = false },
                contentAlignment = Alignment.BottomCenter
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    color = CinemaSurface,
                    border = BorderStroke(1.dp, CinemaBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .clickable(enabled = false) {}
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isSingleMergedFile) "Jump to Chapter" else "Seasons & Episodes",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            IconButton(onClick = { showEpisodeSheet = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Close list", tint = TextSecondary)
                            }
                        }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(episodesList) { idx, ep ->
                                val active = idx == currentEpisodeIndex
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) CinovaGold.copy(alpha = 0.16f) else CinemaSurfaceHigh,
                                    border = BorderStroke(1.dp, if (active) CinovaGold else CinemaBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            currentEpisodeIndex = idx
                                            if (isSingleMergedFile) {
                                                exoPlayer.seekTo(ep.chapterStartMs.coerceAtLeast(0L))
                                                exoPlayer.play()
                                            } else if (isPlaylistMode) {
                                                exoPlayer.seekToDefaultPosition(idx)
                                                exoPlayer.play()
                                            }
                                            showEpisodeSheet = false
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${ep.codeLabel()} • ${ep.title}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = if (active) CinovaGold else TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (isSingleMergedFile) {
                                                Text("Starts at ${CinovaFormatters.formatDurationMs(ep.chapterStartMs)}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily), color = TextSecondary)
                                            } else if (ep.duration.isNotBlank()) {
                                                Text(ep.duration, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                            }
                                        }
                                        if (active) {
                                            Text("NOW", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = CinovaGold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
