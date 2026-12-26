package com.example.ui.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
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
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.iptv.PlaybackDiagnostics
import com.example.data.local.ChannelEntity
import com.example.data.model.BufferProfile
import com.example.data.model.PlaybackRequest
import com.example.ui.components.Lili8kLogo
import com.example.ui.components.liliFocusableCard
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.GoldBorderSubtle
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.MidnightSapphire
import com.example.ui.theme.PureIvory
import com.example.ui.theme.SilverMist
import com.example.ui.theme.SurfaceGlass
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
@Composable
fun LiliVideoPlayerScreen(
    request: PlaybackRequest,
    resolvedUrl: String,
    channelsForZapping: List<ChannelEntity>,
    isFavorite: Boolean,
    bufferProfile: BufferProfile,
    userAgent: String,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onZapChannel: (ChannelEntity) -> Unit,
    onSaveProgress: (positionMs: Long, durationMs: Long) -> Unit,
    onRetryResolve: () -> Unit
) {
    val context = LocalContext.current
    var controlsVisible by remember { mutableStateOf(true) }
    var channelDrawerOpen by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var resizeModeIndex by remember { mutableIntStateOf(0) }
    var subtitlesEnabled by remember { mutableStateOf(true) }

    val resizeModes = remember {
        listOf(
            AspectRatioFrameLayout.RESIZE_MODE_FIT to "Adapter",
            AspectRatioFrameLayout.RESIZE_MODE_FILL to "Plein écran",
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Cinéma Zoom"
        )
    }

    var retryCounter by remember { mutableIntStateOf(0) }
    val streamParts = remember(resolvedUrl) { parseStreamUrlAndHeaders(resolvedUrl) }
    val primaryUserAgent = streamParts.headers["User-Agent"] ?: userAgent
    val userAgentCandidates = remember(primaryUserAgent) {
        PlaybackDiagnostics.buildUserAgentCandidates(primaryUserAgent)
    }
    var userAgentIndex by remember(streamParts.cleanUrl, primaryUserAgent) { mutableIntStateOf(0) }
    val activeUserAgent = userAgentCandidates.getOrElse(userAgentIndex) { primaryUserAgent }

    val exoPlayer = remember(context, bufferProfile, activeUserAgent, streamParts.headers) {
        buildExoPlayer(context, bufferProfile, activeUserAgent, streamParts.headers)
    }

    BackHandler(enabled = channelDrawerOpen) {
        channelDrawerOpen = false
    }

    // Keep the orientation lock for the screen lifetime, independent of player rebuilds.
    DisposableEffect(Unit) {
        val activity = context as? Activity
        val originalOrientation = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            if (originalOrientation != null) {
                activity.requestedOrientation = originalOrientation
            }
        }
    }

    // Release the exact player instance whenever its configuration changes or the screen exits.
    DisposableEffect(exoPlayer) {
        onDispose {
            onSaveProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            exoPlayer.release()
        }
    }

    LaunchedEffect(streamParts.cleanUrl, retryCounter, activeUserAgent) {
        if (streamParts.cleanUrl.isBlank()) return@LaunchedEffect
        errorMessage = null
        isBuffering = true
        val mediaItem = MediaItem.Builder()
            .setUri(streamParts.cleanUrl)
            .build()
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                val httpCode = generateSequence<Throwable>(error.cause) { it.cause }
                    .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                    .firstOrNull()
                    ?.responseCode
                if (httpCode != null) {
                    val analysis = PlaybackDiagnostics.analyzeHttpError(
                        httpCode = httpCode,
                        errorCodeName = error.errorCodeName,
                        detail = error.cause?.message
                    )
                    if (analysis.shouldTryAlternateUserAgent && userAgentIndex + 1 < userAgentCandidates.size) {
                        userAgentIndex += 1
                        isBuffering = true
                        return
                    }
                    errorMessage = analysis.message
                    return
                }
                val causeDetail = error.cause?.message?.takeIf { it.isNotBlank() }
                errorMessage = if (causeDetail != null) {
                    "Impossible de lire ce flux (${error.errorCodeName}) : $causeDetail"
                } else {
                    "Impossible de lire ce flux (${error.errorCodeName}). Vérifiez votre connexion ou essayez une autre chaîne."
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    // Progress polling & HUD auto-hide
    LaunchedEffect(exoPlayer, controlsVisible, channelDrawerOpen) {
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            delay(1000L)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, channelDrawerOpen) {
        if (controlsVisible && isPlaying && !channelDrawerOpen) {
            delay(4500L)
            controlsVisible = false
        }
    }

    fun zapRelative(delta: Int) {
        if (channelsForZapping.isEmpty()) return
        val currentIdx = channelsForZapping.indexOfFirst { "CH_${it.id}" == request.itemKey }
        val nextIdx = if (currentIdx < 0) 0 else {
            (currentIdx + delta + channelsForZapping.size) % channelsForZapping.size
        }
        onZapChannel(channelsForZapping[nextIdx])
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { keyEvent ->
                val native = keyEvent.nativeKeyEvent
                if (native.action == AndroidKeyEvent.ACTION_DOWN) {
                    controlsVisible = true
                    when (native.keyCode) {
                        AndroidKeyEvent.KEYCODE_CHANNEL_UP -> {
                            zapRelative(-1); true
                        }
                        AndroidKeyEvent.KEYCODE_CHANNEL_DOWN -> {
                            zapRelative(1); true
                        }
                        AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                            if (!request.isLive && !channelDrawerOpen) {
                                exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L))
                                true
                            } else false
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                            if (!request.isLive && !channelDrawerOpen) {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                true
                            } else false
                        }
                        else -> false
                    }
                } else false
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                controlsVisible = !controlsVisible
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = exoPlayer
                    resizeMode = resizeModes[resizeModeIndex].first
                    keepScreenOn = true
                }
            },
            update = { view ->
                view.resizeMode = resizeModes[resizeModeIndex].first
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering && errorMessage == null) {
            CircularProgressIndicator(
                color = ChampagneGold,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(52.dp)
            )
        }

        // Error overlay
        if (errorMessage != null) {
            Surface(
                color = SurfaceGlass,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, GoldBorderSubtle),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Erreur de lecture",
                        style = MaterialTheme.typography.titleLarge,
                        color = ChampagneGold
                    )
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverMist
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = {
                                errorMessage = null
                                retryCounter++
                                onRetryResolve()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = MidnightSapphire),
                            modifier = Modifier.testTag("player_retry_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Réessayer")
                        }
                        Button(
                            onClick = onBack,
                            colors = ButtonDefaults.buttonColors(containerColor = DeepNavy, contentColor = PureIvory)
                        ) {
                            Text("Retour")
                        }
                    }
                }
            }
        }

        // Controls HUD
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
                            listOf(
                                MidnightSapphire.copy(alpha = 0.85f),
                                Color.Transparent,
                                Color.Transparent,
                                MidnightSapphire.copy(alpha = 0.92f)
                            )
                        )
                    )
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(SurfaceGlass)
                                .focusable()
                                .testTag("player_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Retour",
                                tint = PureIvory
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (request.isLive) {
                                    Surface(
                                        color = LiveCrimson,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "DIRECT",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = PureIvory,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = request.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = PureIvory,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (request.subtitle.isNotBlank()) {
                                Text(
                                    text = request.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SilverMist,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Lili8kLogo(emblemSize = 26.dp, showWordmark = false)

                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(SurfaceGlass)
                                .focusable()
                                .testTag("player_favorite_button")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favoris",
                                tint = if (isFavorite) ChampagneGold else PureIvory
                            )
                        }

                        if (channelsForZapping.isNotEmpty()) {
                            Surface(
                                color = SurfaceGlass,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.liliFocusableCard(
                                    shape = RoundedCornerShape(14.dp),
                                    onClick = { channelDrawerOpen = !channelDrawerOpen }
                                ).testTag("player_channels_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.List, contentDescription = null, tint = ChampagneGold)
                                    Text("Chaînes", color = PureIvory, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }

                // Bottom Playback Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!request.isLive && durationMs > 0L) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = formatTimeMs(positionMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = PureIvory
                            )
                            Slider(
                                value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                                onValueChange = { exoPlayer.seekTo(it.toLong()) },
                                valueRange = 0f..durationMs.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = ChampagneGold,
                                    activeTrackColor = ChampagneGold,
                                    inactiveTrackColor = PureIvory.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = formatTimeMs(durationMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = SilverMist
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (channelsForZapping.isNotEmpty()) {
                                IconButton(
                                    onClick = { zapRelative(-1) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(SurfaceGlass)
                                        .focusable()
                                        .testTag("player_ch_prev")
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Chaîne précédente", tint = PureIvory)
                                }
                            }

                            if (!request.isLive) {
                                IconButton(
                                    onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(SurfaceGlass)
                                        .focusable()
                                ) {
                                    Icon(Icons.Rounded.Replay10, contentDescription = "-10 secondes", tint = PureIvory)
                                }
                            }

                            IconButton(
                                onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(ChampagneGold)
                                    .focusable()
                                    .testTag("player_play_pause")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Lecture",
                                    tint = MidnightSapphire,
                                    modifier = Modifier.size(30.dp)
                                )
                            }

                            if (!request.isLive) {
                                IconButton(
                                    onClick = { exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(SurfaceGlass)
                                        .focusable()
                                ) {
                                    Icon(Icons.Rounded.Forward10, contentDescription = "+10 secondes", tint = PureIvory)
                                }
                            }

                            if (channelsForZapping.isNotEmpty()) {
                                IconButton(
                                    onClick = { zapRelative(1) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(SurfaceGlass)
                                        .focusable()
                                        .testTag("player_ch_next")
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Chaîne suivante", tint = PureIvory)
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = SurfaceGlass,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.liliFocusableCard(
                                    shape = RoundedCornerShape(12.dp),
                                    onClick = {
                                        subtitlesEnabled = !subtitlesEnabled
                                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                            .buildUpon()
                                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesEnabled)
                                            .build()
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.ClosedCaption,
                                        contentDescription = "Sous-titres",
                                        tint = if (subtitlesEnabled) ChampagneGold else SilverMist
                                    )
                                    Text(
                                        text = if (subtitlesEnabled) "ST Actifs" else "ST Off",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = PureIvory
                                    )
                                }
                            }

                            Surface(
                                color = SurfaceGlass,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.liliFocusableCard(
                                    shape = RoundedCornerShape(12.dp),
                                    onClick = {
                                        resizeModeIndex = (resizeModeIndex + 1) % resizeModes.size
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.AspectRatio, contentDescription = "Format image", tint = ChampagneGold)
                                    Text(
                                        text = resizeModes[resizeModeIndex].second,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = PureIvory
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Slide-over Zapping Channel Drawer
        AnimatedVisibility(
            visible = channelDrawerOpen,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Surface(
                color = DeepNavy.copy(alpha = 0.95f),
                border = BorderStroke(1.dp, GoldBorderSubtle),
                shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
                modifier = Modifier
                    .width(340.dp)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Zapping Rapide",
                            style = MaterialTheme.typography.titleLarge,
                            color = ChampagneGold
                        )
                        IconButton(onClick = { channelDrawerOpen = false }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Fermer", tint = PureIvory)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(channelsForZapping, key = { it.id }) { ch ->
                            val isCurrent = "CH_${ch.id}" == request.itemKey
                            Surface(
                                color = if (isCurrent) ChampagneGold.copy(alpha = 0.16f) else MidnightSapphire.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liliFocusableCard(
                                        shape = RoundedCornerShape(12.dp),
                                        onClick = {
                                            onZapChannel(ch)
                                            channelDrawerOpen = false
                                        }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = ch.channelNumber.toString().padStart(2, '0'),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ChampagneGold
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ch.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = PureIvory,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = ch.category,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = SilverMist,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        color = ChampagneGold.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = ch.qualityBadge,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ChampagneGold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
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

private data class ParsedStreamUrl(
    val cleanUrl: String,
    val headers: Map<String, String>
)

private fun parseStreamUrlAndHeaders(rawUrl: String): ParsedStreamUrl {
    val idx = rawUrl.indexOf('|')
    if (idx < 0) return ParsedStreamUrl(rawUrl.trim(), emptyMap())
    val base = rawUrl.substring(0, idx).trim()
    val headerPart = rawUrl.substring(idx + 1)
    val map = mutableMapOf<String, String>()
    headerPart.split('&').forEach { pair ->
        val eq = pair.indexOf('=')
        if (eq > 0) {
            val k = pair.substring(0, eq).trim()
            val v = pair.substring(eq + 1).trim()
            if (k.isNotEmpty() && v.isNotEmpty()) map[k] = v
        }
    }
    return ParsedStreamUrl(base, map)
}

@OptIn(UnstableApi::class)
private fun buildExoPlayer(
    context: Context,
    profile: BufferProfile,
    userAgent: String,
    extraHeaders: Map<String, String> = emptyMap()
): ExoPlayer {
    val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
        .setUserAgent(userAgent)
    val sanitizedHeaders = extraHeaders.filterKeys { !it.equals("User-Agent", ignoreCase = true) }
    if (sanitizedHeaders.isNotEmpty()) {
        dataSourceFactory.setDefaultRequestProperties(sanitizedHeaders)
    }

    val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            profile.minBufferMs,
            profile.maxBufferMs,
            profile.playbackMs,
            profile.playbackMs * 2
        )
        .build()

    return ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
        .setLoadControl(loadControl)
        .build()
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}
