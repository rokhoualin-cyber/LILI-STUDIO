package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Brush
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.ChannelEntity
import com.example.ui.components.Lili3DOrbIcon
import com.example.ui.components.Lili3DPrismPanel
import com.example.ui.components.Lili3DStageBanner
import com.example.ui.components.LiliSectionHeader
import com.example.ui.components.liliFocusableCard
import com.example.ui.components.rememberIsAppResumed
import com.example.ui.player.LiliAudioPlayerController
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType
import kotlin.math.abs
import kotlin.math.sin

data class RadioStationItem(
    val id: String,
    val name: String,
    val genre: String,
    val country: String,
    val streamUrl: String
)

private val publicRadioStations = listOf(
    RadioStationItem("coran_sa", "Radio Coran — Makkah", "Coran & Spiritualité", "Arabie Saoudite", "https://stream.radiojar.com/8s5u5tpdtwzuv"),
    RadioStationItem("fip", "FIP Radio France", "Éclectique & Cinéma", "France", "https://icecast.radiofrance.fr/fip-midfi.mp3"),
    RadioStationItem("fmusique", "France Musique", "Classique & Bandes Originales", "France", "https://icecast.radiofrance.fr/francemusique-midfi.mp3"),
    RadioStationItem("finter", "France Inter", "Culture & Info", "France", "https://icecast.radiofrance.fr/franceinter-midfi.mp3"),
    RadioStationItem("rfi", "RFI Monde", "Actualités Internationales", "France", "https://rfimonde64k.ice.infomaniak.ch/rfimonde-64k.mp3"),
    RadioStationItem("mc_doualiya", "Monte Carlo Doualiya", "Musique & Info Arabe", "International", "https://montecarlodoualiya128k.ice.infomaniak.ch/mc-doualiya.mp3"),
    RadioStationItem("jazz24", "Jazz24", "Jazz Lounge", "International", "https://live.amperwave.net/direct/ppm-jazz24aac-ibc1"),
    RadioStationItem("somafm", "SomaFM Groove Salad", "Ambient & Chillout", "International", "https://ice2.somafm.com/groovesalad-128-mp3")
)

@Composable
fun MusiqueRadioScreen(
    allChannels: List<ChannelEntity>,
    audioController: LiliAudioPlayerController,
    isWideLayout: Boolean
) {
    val palette = LiliTheme.colors
    val isTv = LocalLiliDeviceType.current == LiliDeviceType.ANDROID_TV
    val audioState by audioController.state.collectAsStateWithLifecycle()

    val iptvMusicStations = remember(allChannels) {
        allChannels.filter { ch ->
            val hay = "${ch.name} ${ch.category}".lowercase()
            hay.contains("radio") || hay.contains("music") || hay.contains("musique") || hay.contains("fm")
        }.map { ch ->
            RadioStationItem(
                id = "iptv_${ch.id}",
                name = ch.name,
                genre = ch.category,
                country = "Abonnement IPTV",
                streamUrl = ch.streamUrl
            )
        }
    }

    val stations = remember(iptvMusicStations) {
        iptvMusicStations + publicRadioStations
    }
    var selectedIdx by remember { mutableIntStateOf(0) }

    fun playIndex(idx: Int) {
        if (stations.isEmpty()) return
        val safe = ((idx % stations.size) + stations.size) % stations.size
        selectedIdx = safe
        val st = stations[safe]
        audioController.playAudio(st.name, "${st.genre} • ${st.country}", st.streamUrl, isLive = true)
    }

    val padH = if (isTv) 40.dp else if (isWideLayout) 28.dp else 16.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = padH, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LiliSectionHeader(
            icon = Icons.Rounded.Radio,
            title = "MUSIQUE & RADIO",
            subtitle = "Stations radio en direct et flux musicaux avec reconnexion automatique.",
            countBadge = "${stations.size} stations"
        )

        val isAppResumed by rememberIsAppResumed()
        val animateEq = audioState.isPlaying && isAppResumed
        val eqPhase = if (animateEq) {
            val transition = rememberInfiniteTransition(label = "lili_eq")
            val p by transition.animateFloat(
                initialValue = 0f,
                targetValue = (Math.PI * 2.0).toFloat(),
                animationSpec = infiniteRepeatable(
                    animation = tween(1400, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "eq_phase"
            )
            p
        } else 0f

        // 3D Acoustic Concert Stage Player Console
        Lili3DStageBanner(
            backdropRes = R.drawable.bg3d_music,
            shape = RoundedCornerShape(28.dp),
            accentTint = palette.secondaryLight,
            scrimStrength = 0.85f
        ) {
            Column(modifier = Modifier.padding(if (isTv) 22.dp else 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "STUDIO ACOUSTIQUE 3D",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primarySoft,
                        fontWeight = FontWeight.Bold
                    )
                    // Minimalist animated equalizer bars
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.height(22.dp)
                    ) {
                        repeat(7) { barIdx ->
                            val frac = if (animateEq) {
                                (0.28f + 0.72f * abs(sin(eqPhase + barIdx * 0.75f))).coerceIn(0.25f, 1f)
                            } else 0.25f + (barIdx % 3) * 0.14f
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height((22f * frac).dp)
                                    .background(
                                        Brush.verticalGradient(listOf(palette.primarySoft, palette.primary, palette.secondaryLight)),
                                        RoundedCornerShape(2.dp)
                                    )
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(color = palette.primary.copy(alpha = 0.18f), shape = CircleShape, modifier = Modifier.size(46.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                if (audioState.isBuffering) {
                                    CircularProgressIndicator(color = palette.primary, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Radio, contentDescription = null, tint = palette.primary)
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = audioState.title.ifBlank { stations.getOrNull(selectedIdx)?.name ?: "Sélectionnez une station" },
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${audioState.statusText} ${if (audioState.subtitle.isNotBlank()) "• ${audioState.subtitle}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (audioState.errorMessage != null) palette.liveBadge else palette.primarySoft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { playIndex(selectedIdx - 1) }) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Précédent", tint = palette.primary)
                        }
                        Surface(
                            color = palette.primary,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(48.dp)
                                .liliFocusableCard(shape = CircleShape, onClick = {
                                    if (audioState.streamUrl.isBlank()) playIndex(selectedIdx)
                                    else audioController.togglePlayPause()
                                })
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (audioState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (audioState.isPlaying) "Pause" else "Écouter",
                                    tint = palette.background
                                )
                            }
                        }
                        IconButton(onClick = { playIndex(selectedIdx + 1) }) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Suivant", tint = palette.primary)
                        }
                        IconButton(onClick = { audioController.stop() }) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Arrêter", tint = palette.textSecondary)
                        }
                    }
                }

                if (audioState.errorMessage != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(audioState.errorMessage.orEmpty(), color = palette.liveBadge, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { audioController.retry() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = palette.primary)
                            Spacer(Modifier.width(4.dp))
                            Text("Réessayer", color = palette.primary)
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            itemsIndexed(stations, key = { _, st -> st.id }) { idx, st ->
                val isCurrent = audioState.streamUrl == st.streamUrl && st.streamUrl.isNotBlank()
                Surface(
                    color = if (isCurrent) palette.primary.copy(alpha = 0.16f) else palette.surfaceGlass,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .liliFocusableCard(
                            shape = RoundedCornerShape(14.dp),
                            onClick = { playIndex(idx) }
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = if (isCurrent) palette.primary else palette.secondaryLight
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(st.name, style = MaterialTheme.typography.titleMedium, color = palette.primarySoft, fontWeight = FontWeight.SemiBold)
                            Text("${st.genre} • ${st.country}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                        Text(
                            text = if (isCurrent && audioState.isPlaying) "EN LECTURE" else "Écouter",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
