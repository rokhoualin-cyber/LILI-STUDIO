package com.example.ui.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

data class AudioPlaybackUiState(
    val title: String = "",
    val subtitle: String = "",
    val streamUrl: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isLiveRadio: Boolean = true,
    val statusText: String = "Prêt",
    val errorMessage: String? = null
)

class LiliAudioPlayerController(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private var player: ExoPlayer? = null
    private var reconnectJob: Job? = null
    private var lastTitle = ""
    private var lastSubtitle = ""
    private var lastUrl = ""
    private var lastIsLive = true

    private val _state = MutableStateFlow(AudioPlaybackUiState())
    val state: StateFlow<AudioPlaybackUiState> = _state.asStateFlow()

    @OptIn(UnstableApi::class)
    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
        val dsFactory = OkHttpDataSource.Factory(okHttp)
            .setUserAgent("LILI8K-Audio/1.0 (Android)")

        return ExoPlayer.Builder(appContext)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dsFactory))
            .build()
            .also { exo ->
                exo.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        val buffering = playbackState == Player.STATE_BUFFERING
                        val status = when (playbackState) {
                            Player.STATE_BUFFERING -> "Connexion au flux..."
                            Player.STATE_READY -> if (exo.isPlaying) "En direct" else "En pause"
                            Player.STATE_ENDED -> "Lecture terminée"
                            else -> "Inactif"
                        }
                        _state.update {
                            it.copy(
                                isBuffering = buffering,
                                statusText = status,
                                errorMessage = if (playbackState == Player.STATE_READY) null else it.errorMessage
                            )
                        }
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.update {
                            it.copy(
                                isPlaying = isPlaying,
                                statusText = if (isPlaying) "En direct" else if (it.isBuffering) "Connexion..." else "En pause"
                            )
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        _state.update {
                            it.copy(
                                isPlaying = false,
                                isBuffering = false,
                                statusText = "Connexion interrompue",
                                errorMessage = "Flux audio indisponible (${error.errorCodeName}). Appuyez sur Réessayer."
                            )
                        }
                        if (lastIsLive && lastUrl.isNotBlank()) {
                            scheduleAutoRetry()
                        }
                    }
                })
                player = exo
            }
    }

    fun playAudio(title: String, subtitle: String, streamUrl: String, isLive: Boolean = true) {
        if (streamUrl.isBlank()) return
        reconnectJob?.cancel()
        lastTitle = title
        lastSubtitle = subtitle
        lastUrl = streamUrl
        lastIsLive = isLive

        _state.value = AudioPlaybackUiState(
            title = title,
            subtitle = subtitle,
            streamUrl = streamUrl,
            isPlaying = false,
            isBuffering = true,
            isLiveRadio = isLive,
            statusText = "Connexion au flux..."
        )
        val exo = ensurePlayer()
        exo.setMediaItem(MediaItem.fromUri(streamUrl))
        exo.prepare()
        exo.playWhenReady = true
    }

    fun togglePlayPause() {
        val exo = player ?: return
        if (exo.isPlaying) {
            exo.pause()
        } else {
            exo.play()
        }
    }

    fun retry() {
        if (lastUrl.isNotBlank()) {
            playAudio(lastTitle, lastSubtitle, lastUrl, lastIsLive)
        }
    }

    fun stop() {
        reconnectJob?.cancel()
        player?.stop()
        _state.update {
            it.copy(isPlaying = false, isBuffering = false, statusText = "Arrêté")
        }
    }

    private fun scheduleAutoRetry() {
        reconnectJob?.cancel()
        reconnectJob = scope.launch(Dispatchers.Main) {
            delay(4000L)
            if (lastUrl.isNotBlank() && _state.value.errorMessage != null) {
                playAudio(lastTitle, lastSubtitle, lastUrl, lastIsLive)
            }
        }
    }

    fun release() {
        reconnectJob?.cancel()
        player?.release()
        player = null
    }
}
