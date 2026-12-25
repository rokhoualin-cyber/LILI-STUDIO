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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ChannelEntity
import com.example.data.local.VodItemEntity
import com.example.data.remote.NewsArticleItem
import com.example.data.remote.SportAndDiscoveryService
import com.example.data.remote.SportMatchItem
import com.example.data.remote.SportStandingRow
import com.example.ui.components.ChannelRowItem
import com.example.ui.components.CinemaPosterCard
import com.example.ui.components.Lili3DMetricTile
import com.example.ui.components.Lili3DOrbIcon
import com.example.ui.components.Lili3DPrismPanel
import com.example.ui.components.Lili3DStageBanner
import com.example.ui.components.LiliSectionHeader
import com.example.ui.components.liliFocusableCard
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType
import kotlinx.coroutines.launch

private data class SportLeagueOption(val id: String, val name: String)

@Composable
fun SportScreen(
    sportChannels: List<ChannelEntity>,
    vodItems: List<VodItemEntity>,
    favoriteKeys: Set<String>,
    parentalLockedAdult: Boolean,
    isWideLayout: Boolean,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onOpenVodDetail: (VodItemEntity) -> Unit,
    onAddSubscription: () -> Unit
) {
    val palette = LiliTheme.colors
    val isTv = LocalLiliDeviceType.current == LiliDeviceType.ANDROID_TV
    val scope = rememberCoroutineScope()
    val service = remember { SportAndDiscoveryService() }

    val leagues = remember {
        listOf(
            SportLeagueOption("4334", "Ligue 1"),
            SportLeagueOption("4328", "Premier League"),
            SportLeagueOption("4335", "La Liga"),
            SportLeagueOption("4332", "Serie A"),
            SportLeagueOption("4331", "Bundesliga"),
            SportLeagueOption("4480", "Champions League"),
            SportLeagueOption("4481", "Europa League")
        )
    }
    val subTabs = listOf("Matchs & Scores", "Classements", "Actualités Sport", "Chaînes Direct", "Docs Sport")
    var selectedSubTab by remember { mutableIntStateOf(0) }
    var selectedLeague by remember { mutableStateOf(leagues.first()) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var upcomingMatches by remember { mutableStateOf<List<SportMatchItem>>(emptyList()) }
    var recentMatches by remember { mutableStateOf<List<SportMatchItem>>(emptyList()) }
    var standings by remember { mutableStateOf<List<SportStandingRow>>(emptyList()) }
    var sportNews by remember { mutableStateOf<List<NewsArticleItem>>(emptyList()) }

    val sportDocs = remember(vodItems) {
        vodItems.filter { item ->
            val hay = "${item.title} ${item.category} ${item.genre}".lowercase()
            hay.contains("sport") || hay.contains("foot") || hay.contains("f1") || hay.contains("boxe")
        }
    }

    fun loadSportData() {
        scope.launch {
            isLoading = true
            errorMsg = null
            val matchesRes = service.fetchLeagueMatches(selectedLeague.id)
            matchesRes.onSuccess { (up, past) ->
                upcomingMatches = up
                recentMatches = past
            }.onFailure { err ->
                errorMsg = err.message
            }
            service.fetchLeagueStandings(selectedLeague.id).onSuccess {
                standings = it
            }
            service.fetchRssNews("https://www.france24.com/fr/sports/rss", "France 24 Sport").onSuccess {
                sportNews = it
            }
            isLoading = false
        }
    }

    LaunchedEffect(selectedLeague.id) {
        loadSportData()
    }

    val padH = if (isTv) 40.dp else if (isWideLayout) 28.dp else 16.dp

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = padH, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Lili3DStageBanner(
                backdropRes = R.drawable.bg3d_sport,
                shape = RoundedCornerShape(28.dp),
                accentTint = palette.liveBadge,
                scrimStrength = 0.84f
            ) {
                Column(
                    modifier = Modifier.padding(if (isTv) 26.dp else 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Lili3DOrbIcon(
                                icon = Icons.Rounded.SportsSoccer,
                                size = if (isTv) 52.dp else 44.dp,
                                accentColor = palette.liveBadge
                            )
                            Column {
                                Text(
                                    text = "ARENA SPORT 3D",
                                    style = if (isTv) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
                                    color = palette.primarySoft,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Matchs en direct, scores, classements & chaînes HD",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    maxLines = 2
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { loadSportData() },
                            border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.6f))
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Actualiser", tint = palette.primary)
                            if (isWideLayout) {
                                Spacer(Modifier.width(6.dp))
                                Text("Actualiser", color = palette.primarySoft)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Lili3DMetricTile(
                            label = "Chaînes Direct",
                            value = "${sportChannels.size}",
                            icon = Icons.Rounded.LiveTv,
                            accentColor = palette.liveBadge,
                            modifier = Modifier.weight(1f)
                        )
                        Lili3DMetricTile(
                            label = "Matchs",
                            value = "${upcomingMatches.size + recentMatches.size}",
                            icon = Icons.Rounded.SportsSoccer,
                            accentColor = palette.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Sub-tabs
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(subTabs.indices.toList()) { idx ->
                    val selected = idx == selectedSubTab
                    Surface(
                        color = if (selected) palette.primary else palette.surfaceGlass,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.liliFocusableCard(
                            shape = RoundedCornerShape(12.dp),
                            onClick = { selectedSubTab = idx }
                        )
                    ) {
                        Text(
                            text = subTabs[idx],
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) palette.background else palette.primarySoft,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        if (selectedSubTab == 0 || selectedSubTab == 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(leagues, key = { it.id }) { lg ->
                        val active = lg.id == selectedLeague.id
                        Surface(
                            color = if (active) palette.secondary.copy(alpha = 0.35f) else palette.surfaceGlass,
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(1.dp, if (active) palette.secondaryLight else palette.borderSubtle),
                            modifier = Modifier.liliFocusableCard(
                                shape = RoundedCornerShape(99.dp),
                                onClick = { selectedLeague = lg }
                            )
                        ) {
                            Text(
                                text = lg.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primarySoft,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        if (isLoading) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = palette.primary, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Text("Chargement des données sportives...", color = palette.primarySoft)
                }
            }
        }

        if (errorMsg != null && selectedSubTab in 0..2) {
            item {
                Surface(
                    color = palette.surfaceGlass,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.liveBadge.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "Données en direct indisponibles : ${errorMsg.orEmpty()}",
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        when (selectedSubTab) {
            0 -> {
                if (upcomingMatches.isNotEmpty()) {
                    item {
                        Text("Rencontres à venir • ${selectedLeague.name}", style = MaterialTheme.typography.titleLarge, color = palette.primary)
                    }
                    items(upcomingMatches.take(10), key = { "up_${it.id}" }) { m ->
                        SportMatchCard(match = m)
                    }
                }
                if (recentMatches.isNotEmpty()) {
                    item {
                        Text("Derniers résultats • ${selectedLeague.name}", style = MaterialTheme.typography.titleLarge, color = palette.primary)
                    }
                    items(recentMatches.take(12), key = { "past_${it.id}" }) { m ->
                        SportMatchCard(match = m)
                    }
                }
            }

            1 -> {
                if (standings.isEmpty() && !isLoading) {
                    item {
                        Text("Classement indisponible pour ${selectedLeague.name} actuellement.", color = palette.textSecondary)
                    }
                } else {
                    items(standings, key = { "${it.rank}_${it.teamName}" }) { row ->
                        Surface(
                            color = palette.surfaceGlass,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.8.dp, palette.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("#${row.rank}", color = palette.primary, fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp))
                                Text(row.teamName, color = palette.primarySoft, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("J:${row.played}", color = palette.textSecondary, style = MaterialTheme.typography.labelMedium)
                                Text("${row.points} pts", color = palette.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            2 -> {
                if (sportNews.isEmpty() && !isLoading) {
                    item {
                        Text("Actualités sportives indisponibles hors connexion.", color = palette.textSecondary)
                    }
                } else {
                    items(sportNews, key = { it.id }) { article ->
                        Surface(
                            color = palette.surfaceGlass,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(0.8.dp, palette.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Newspaper, contentDescription = null, tint = palette.primary, modifier = Modifier.size(16.dp))
                                    Text("${article.source} • ${article.publishedAt}", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                                }
                                Text(article.title, style = MaterialTheme.typography.titleMedium, color = palette.primarySoft, fontWeight = FontWeight.Bold)
                                if (article.summary.isNotBlank()) {
                                    Text(article.summary, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                if (sportChannels.isEmpty()) {
                    item {
                        EmptySubscriptionPromptCard(
                            icon = Icons.Rounded.LiveTv,
                            title = "Aucune chaîne sport dans vos sources",
                            description = "Ajoutez un abonnement IPTV pour accéder directement à vos chaînes sportives.",
                            onAddSubscription = onAddSubscription
                        )
                    }
                } else {
                    items(sportChannels, key = { it.id }) { ch ->
                        ChannelRowItem(
                            channel = ch,
                            isFavorite = favoriteKeys.contains("CH_${ch.id}"),
                            isLocked = parentalLockedAdult && ch.isAdult,
                            onPlay = { onPlayChannel(ch) },
                            onToggleFavorite = { onToggleFavorite(ch) }
                        )
                    }
                }
            }

            4 -> {
                if (sportDocs.isEmpty()) {
                    item {
                        EmptySubscriptionPromptCard(
                            icon = Icons.Rounded.Movie,
                            title = "Aucun documentaire sportif dans vos abonnements",
                            description = "Les documentaires sportifs de vos sources VOD apparaîtront automatiquement ici.",
                            onAddSubscription = onAddSubscription
                        )
                    }
                } else {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(sportDocs, key = { it.id }) { vod ->
                                CinemaPosterCard(
                                    item = vod,
                                    isLocked = parentalLockedAdult && vod.isAdult,
                                    width = 152.dp,
                                    onClick = { onOpenVodDetail(vod) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SportMatchCard(match: SportMatchItem) {
    val palette = LiliTheme.colors
    Lili3DPrismPanel(
        shape = RoundedCornerShape(18.dp),
        accentColor = palette.liveBadge,
        elevation = 8.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(match.league, style = MaterialTheme.typography.labelSmall, color = palette.primary)
                Text("${match.dateText} ${match.timeText}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(match.homeTeam, style = MaterialTheme.typography.titleMedium, color = palette.primarySoft, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Surface(color = palette.primary.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                    val scoreLabel = if (match.homeScore.isNotBlank() && match.awayScore.isNotBlank()) {
                        "${match.homeScore} - ${match.awayScore}"
                    } else "À venir"
                    Text(scoreLabel, color = palette.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
                Text(match.awayTeam, style = MaterialTheme.typography.titleMedium, color = palette.primarySoft, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (match.venue.isNotBlank() || match.statusText.isNotBlank()) {
                Text(
                    text = listOfNotNull(match.venue.takeIf { it.isNotBlank() }, match.statusText.takeIf { it.isNotBlank() }).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
fun EmptySubscriptionPromptCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    onAddSubscription: () -> Unit
) {
    val palette = LiliTheme.colors
    Surface(
        color = palette.surfaceGlass,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = palette.primary, modifier = Modifier.size(42.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.primary)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            Button(
                onClick = onAddSubscription,
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.background),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Ajouter un abonnement", fontWeight = FontWeight.Bold)
            }
        }
    }
}
