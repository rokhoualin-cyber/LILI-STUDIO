package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ChannelEntity
import com.example.ui.components.liliFocusableCard
import com.example.ui.player.LiliAudioPlayerController
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType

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
        Text("MUSIQUE & RADIO", style = MaterialTheme.typography.displayMedium, color = palette.primary)
        Text(
            text = "Stations radio en direct et flux musicaux avec reconnexion automatique.",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )

        // Active Audio Player Console
        Surface(
            color = palette.surface.copy(alpha = 0.88f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.2.dp, palette.primary.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
