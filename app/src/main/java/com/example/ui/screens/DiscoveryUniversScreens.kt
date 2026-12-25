package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ChannelEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.VodItemEntity
import com.example.data.local.WatchHistoryEntity
import com.example.data.remote.BookItem
import com.example.data.remote.CinemaDiscoveryItem
import com.example.data.remote.CultureArticleItem
import com.example.data.remote.NewsArticleItem
import com.example.data.remote.SportAndDiscoveryService
import com.example.ui.components.ChannelRowItem
import com.example.ui.components.CinemaPosterCard
import com.example.ui.components.Lili3DMetricTile
import com.example.ui.components.Lili3DOrbIcon
import com.example.ui.components.Lili3DPrismPanel
import com.example.ui.components.Lili3DStageBanner
import com.example.ui.components.LiliSearchField
import com.example.ui.components.LiliSectionHeader
import com.example.ui.components.lili3dTiltCard
import com.example.ui.components.liliFocusableCard
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType
import kotlinx.coroutines.launch

@Composable
fun KidsScreen(
    allChannels: List<ChannelEntity>,
    allVod: List<VodItemEntity>,
    favoriteKeys: Set<String>,
    isWideLayout: Boolean,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavoriteChannel: (ChannelEntity) -> Unit,
    onOpenVodDetail: (VodItemEntity) -> Unit,
    onAddSubscription: () -> Unit
) {
    val palette = LiliTheme.colors
    val isTv = LocalLiliDeviceType.current == LiliDeviceType.ANDROID_TV
    val kidsKw = listOf("kid", "enfant", "jeunesse", "cartoon", "disney", "nickelodeon", "gulli", "tiji", "anime", "animation", "family")

    val kidsVod = remember(allVod) {
        allVod.filter { !it.isAdult && kidsKw.any { kw -> "${it.title} ${it.category} ${it.genre}".lowercase().contains(kw) } }
    }
    val kidsChannels = remember(allChannels) {
        allChannels.filter { !it.isAdult && kidsKw.any { kw -> "${it.name} ${it.category}".lowercase().contains(kw) } }
    }
    val padH = if (isTv) 40.dp else if (isWideLayout) 28.dp else 16.dp

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = padH, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Lili3DStageBanner(
                backdropRes = R.drawable.bg3d_kids,
                shape = RoundedCornerShape(28.dp),
                accentTint = palette.secondaryLight,
                scrimStrength = 0.80f
            ) {
                Column(modifier = Modifier.padding(if (isTv) 24.dp else 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Lili3DOrbIcon(icon = Icons.Rounded.ChildCare, size = if (isTv) 52.dp else 44.dp, accentColor = palette.secondaryLight)
                        Column {
                            Text("KIDS — MONDE ENCHANTÉ 3D", style = if (isTv) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium, color = palette.primarySoft, fontWeight = FontWeight.Bold)
                            Text("Dessins animés, films familiaux et chaînes jeunesse (18+ exclus).", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Lili3DMetricTile(label = "Films & Séries", value = "${kidsVod.size}", icon = Icons.Rounded.Star, accentColor = palette.primary, modifier = Modifier.weight(1f))
                        Lili3DMetricTile(label = "Chaînes Kids", value = "${kidsChannels.size}", icon = Icons.Rounded.ChildCare, accentColor = palette.secondaryLight, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        if (kidsVod.isNotEmpty()) {
            item {
                Text("Films & Séries Enfants (${kidsVod.size})", style = MaterialTheme.typography.titleLarge, color = palette.primary)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(kidsVod, key = { it.id }) { vod ->
                        CinemaPosterCard(item = vod, isLocked = false, width = 152.dp, onClick = { onOpenVodDetail(vod) })
                    }
                }
            }
        }
        if (kidsChannels.isNotEmpty()) {
            item { Text("Chaînes Jeunesse (${kidsChannels.size})", style = MaterialTheme.typography.titleLarge, color = palette.primary) }
            items(kidsChannels, key = { it.id }) { ch ->
                ChannelRowItem(ch, isFavorite = favoriteKeys.contains("CH_${ch.id}"), isLocked = false, onPlay = { onPlayChannel(ch) }, onToggleFavorite = { onToggleFavoriteChannel(ch) })
            }
        }
        if (kidsVod.isEmpty() && kidsChannels.isEmpty()) {
            item {
                EmptySubscriptionPromptCard(
                    icon = Icons.Rounded.ChildCare,
                    title = "Aucun contenu Kids détecté dans vos sources",
                    description = "Connectez une playlist contenant des chaînes Jeunesse ou films d'animation pour remplir cet espace.",
                    onAddSubscription = onAddSubscription
                )
            }
        }
    }
}

@Composable
fun CinemaDiscoveryScreen(
    allVod: List<VodItemEntity>,
    isWideLayout: Boolean,
    onOpenVodDetail: (VodItemEntity) -> Unit
) {
    val palette = LiliTheme.colors
    val isTv = LocalLiliDeviceType.current == LiliDeviceType.ANDROID_TV
    val scope = rememberCoroutineScope()
    val service = remember { SportAndDiscoveryService() }
    var query by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<CinemaDiscoveryItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun load(q: String) {
        scope.launch {
            isLoading = true
            errorMsg = null
            service.fetchCinemaDiscovery(q)
                .onSuccess { items = it }
                .onFailure { errorMsg = it.message }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { load("") }

    val padH = if (isTv) 40.dp else if (isWideLayout) 28.dp else 16.dp
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = padH, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Lili3DStageBanner(
                backdropRes = R.drawable.bg3d_cinema,
                shape = RoundedCornerShape(28.dp),
                accentTint = palette.primary,
                scrimStrength = 0.85f
            ) {
                Row(
                    modifier = Modifier.padding(if (isTv) 24.dp else 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Lili3DOrbIcon(icon = Icons.Rounded.Theaters, size = if (isTv) 50.dp else 42.dp, accentColor = palette.primary)
                    Column {
                        Text("CINÉMA — DÉCOUVERTE & TENDANCES", style = if (isTv) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium, color = palette.primarySoft, fontWeight = FontWeight.Bold)
                        Text("Explorez les fiches cinéma et retrouvez instantanément vos titres.", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                LiliSearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Rechercher un film ou une série...",
                    testTag = "cinema_search_field",
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { load(query) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.background),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Chercher", fontWeight = FontWeight.Bold)
                }
            }
        }
        if (isLoading) {
            item { CircularProgressIndicator(color = palette.primary) }
        }
        if (errorMsg != null) {
            item { Text(errorMsg.orEmpty(), color = palette.liveBadge) }
        }
        items(items, key = { it.id }) { item ->
            val localMatch = remember(item.title, allVod) {
                allVod.firstOrNull { it.title.contains(item.title, ignoreCase = true) }
            }
            Surface(
                color = palette.surfaceGlass,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.9.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (item.posterUrl.isNotBlank()) {
                        Surface(shape = RoundedCornerShape(10.dp), modifier = Modifier.width(68.dp).aspectRatio(0.68f)) {
                            AsyncImage(model = item.posterUrl, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    } else {
                        Icon(Icons.Rounded.Theaters, contentDescription = null, tint = palette.primary, modifier = Modifier.size(44.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, color = palette.primary, fontWeight = FontWeight.Bold)
                        Text("${item.premiered} • ${item.genre} ${if (item.rating.isNotBlank()) "• ★ ${item.rating}" else ""}", style = MaterialTheme.typography.labelSmall, color = palette.primarySoft)
                        if (item.summary.isNotBlank()) {
                            Text(item.summary, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        if (localMatch != null) {
                            OutlinedButton(onClick = { onOpenVodDetail(localMatch) }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = palette.primary)
                                Text("Disponible dans votre source", color = palette.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CultureScreen(
    allChannels: List<ChannelEntity>,
    favoriteKeys: Set<String>,
    parentalLockedAdult: Boolean,
    isWideLayout: Boolean,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavoriteChannel: (ChannelEntity) -> Unit
) {
    val palette = LiliTheme.colors
    val isTv = LocalLiliDeviceType.current == LiliDeviceType.ANDROID_TV
    val scope = rememberCoroutineScope()
    val service = remember { SportAndDiscoveryService() }
    var articles by remember { mutableStateOf<List<CultureArticleItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val culturalChannels = remember(allChannels) {
        allChannels.filter { ch ->
            val hay = "${ch.name} ${ch.category}".lowercase()
            hay.contains("arte") || hay.contains("culture") || hay.contains("tv5") || hay.contains("histoire")
        }
    }

    LaunchedEffect(Unit) {
        scope.launch {
            isLoading = true
            service.fetchCultureTopics()
                .onSuccess { articles = it }
                .onFailure { errorMsg = it.message }
            isLoading = false
        }
    }

    val padH = if (isTv) 40.dp else if (isWideLayout) 28.dp else 16.dp
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = padH, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Lili3DStageBanner(
                backdropRes = R.drawable.bg3d_library,
                shape = RoundedCornerShape(28.dp),
                accentTint = palette.primary,
                scrimStrength = 0.85f
            ) {
                Row(
                    modifier = Modifier.padding(if (isTv) 24.dp else 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Lili3DOrbIcon(icon = Icons.Rounded.MenuBook, size = if (isTv) 50.dp else 42.dp, accentColor = palette.primary)
                    Column {
                        Text("CULTURE & PATRIMOINE", style = if (isTv) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium, color = palette.primarySoft, fontWeight = FontWeight.Bold)
                        Text("Articles encyclopédiques en direct et chaînes culturelles.", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    }
                }
            }
        }
        if (isLoading) item { CircularProgressIndicator(color = palette.primary) }
        if (errorMsg != null) item { Text(errorMsg.orEmpty(), color = palette.liveBadge) }

        items(articles, key = { it.title }) { art ->
            Surface(
                color = palette.surfaceGlass,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.9.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(art.category, style = MaterialTheme.typography.labelMedium, color = palette.primary)
                    Text(art.title, style = MaterialTheme.typography.titleLarge, color = palette.primarySoft, fontWeight = FontWeight.Bold)
                    Text(art.extract, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                }
            }
        }

        if (culturalChannels.isNotEmpty()) {
            item { Text("Chaînes Culturelles (${culturalChannels.size})", style = MaterialTheme.typography.titleLarge, color = palette.primary) }
            items(culturalChannels, key = { it.id }) { ch ->
                ChannelRowItem(ch, isFavorite = favoriteKeys.contains("CH_${ch.id}"), isLocked = parentalLockedAdult && ch.isAdult, onPlay = { onPlayChannel(ch) }, onToggleFavorite = { onToggleFavoriteChannel(ch) })
            }
        }
    }
}

@Composable
fun LivresScreen(isWideLayout: Boolean) {
    val palette = LiliTheme.colors
    val isTv = LocalLiliDeviceType.current == LiliDeviceType.ANDROID_TV
    val scope = rememberCoroutineScope()
    val service = remember { SportAndDiscoveryService() }
    var query by remember { mutableStateOf("cinéma littérature histoire") }
    var books by remember { mutableStateOf<List<BookItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun loadBooks(q: String) {
        scope.launch {
            isLoading = true
            errorMsg = null
            service.searchBooks(q)
                .onSuccess { books = it }
                .onFailure { errorMsg = it.message }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { loadBooks(query) }

    val padH = if (isTv) 40.dp else if (isWideLayout) 28.dp else 16.dp
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = padH, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Lili3DStageBanner(
                backdropRes = R.drawable.bg3d_library,
                shape = RoundedCornerShape(28.dp),
                accentTint = palette.secondaryLight,
                scrimStrength = 0.85f
            ) {
                Row(
                    modifier = Modifier.padding(if (isTv) 24.dp else 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Lili3DOrbIcon(icon = Icons.Rounded.MenuBook, size = if (isTv) 50.dp else 42.dp, accentColor = palette.secondaryLight)
                    Column {
                        Text("BIBLIOTHÈQUE NUMÉRIQUE 3D", style = if (isTv) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium, color = palette.primarySoft, fontWeight = FontWeight.Bold)
                        Text("Recherchez des ouvrages et références via Open Library.", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                LiliSearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Titre, auteur ou thème...",
                    testTag = "books_search_field",
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { loadBooks(query) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.background),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Chercher", fontWeight = FontWeight.Bold)
                }
            }
        }
        if (isLoading) item { CircularProgressIndicator(color = palette.primary) }
        if (errorMsg != null) item { Text(errorMsg.orEmpty(), color = palette.liveBadge) }

        items(books, key = { it.id }) { book ->
            Surface(
                color = palette.surfaceGlass,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.9.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (book.coverUrl.isNotBlank()) {
                        Surface(shape = RoundedCornerShape(8.dp), modifier = Modifier.width(56.dp).aspectRatio(0.68f)) {
                            AsyncImage(model = book.coverUrl, contentDescription = book.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    } else {
                        Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = palette.primary, modifier = Modifier.size(40.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(book.title, style = MaterialTheme.typography.titleMedium, color = palette.primary, fontWeight = FontWeight.Bold)
                        Text("${book.author} ${if (book.year.isNotBlank()) "• ${book.year}" else ""}", style = MaterialTheme.typography.bodySmall, color = palette.primarySoft)
                        if (book.subject.isNotBlank()) {
                            Text(book.subject, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActualitesScreen(
    allChannels: List<ChannelEntity>,
    favoriteKeys: Set<String>,
    parentalLockedAdult: Boolean,
    isWideLayout: Boolean,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavoriteChannel: (ChannelEntity) -> Unit
) {
    val palette = LiliTheme.colors
    val isTv = LocalLiliDeviceType.current == LiliDeviceType.ANDROID_TV
    val scope = rememberCoroutineScope()
    val service = remember { SportAndDiscoveryService() }
    var headlines by remember { mutableStateOf<List<NewsArticleItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val newsChannels = remember(allChannels) {
        allChannels.filter { ch ->
            val hay = "${ch.name} ${ch.category}".lowercase()
            hay.contains("news") || hay.contains("info") || hay.contains("bfm") || hay.contains("france 24") || hay.contains("franceinfo") || hay.contains("jazeera") || hay.contains("euronews")
        }
    }

    fun loadNews() {
        scope.launch {
            isLoading = true
            errorMsg = null
            service.fetchRssNews("https://www.france24.com/fr/rss", "France 24")
                .onSuccess { headlines = it }
                .onFailure { errorMsg = it.message }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { loadNews() }

    val padH = if (isTv) 40.dp else if (isWideLayout) 28.dp else 16.dp
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = padH, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Lili3DStageBanner(
                backdropRes = R.drawable.bg3d_news,
                shape = RoundedCornerShape(28.dp),
                accentTint = palette.liveBadge,
                scrimStrength = 0.85f
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(if (isTv) 24.dp else 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                        Lili3DOrbIcon(icon = Icons.Rounded.Newspaper, size = if (isTv) 50.dp else 42.dp, accentColor = palette.liveBadge)
                        Column {
                            Text("ACTUALITÉS & INFO LIVE", style = if (isTv) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium, color = palette.primarySoft, fontWeight = FontWeight.Bold)
                            Text("Dépêches mondiales en direct et chaînes d'information.", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        }
                    }
                    OutlinedButton(onClick = { loadNews() }, border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.6f))) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Actualiser", tint = palette.primary)
                    }
                }
            }
        }
        if (isLoading) item { CircularProgressIndicator(color = palette.primary) }
        if (errorMsg != null) item { Text(errorMsg.orEmpty(), color = palette.liveBadge) }

        if (newsChannels.isNotEmpty()) {
            item { Text("Chaînes d'Information Direct (${newsChannels.size})", style = MaterialTheme.typography.titleLarge, color = palette.primary) }
            items(newsChannels.take(10), key = { it.id }) { ch ->
                ChannelRowItem(ch, isFavorite = favoriteKeys.contains("CH_${ch.id}"), isLocked = parentalLockedAdult && ch.isAdult, onPlay = { onPlayChannel(ch) }, onToggleFavorite = { onToggleFavoriteChannel(ch) })
            }
        }

        items(headlines, key = { it.id }) { item ->
            Surface(
                color = palette.surfaceGlass,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.8.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Newspaper, contentDescription = null, tint = palette.primary, modifier = Modifier.size(16.dp))
                        Text("${item.source} • ${item.publishedAt}", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                    }
                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = palette.primarySoft, fontWeight = FontWeight.Bold)
                    if (item.summary.isNotBlank()) {
                        Text(item.summary, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

private data class QuizQuestion(
    val category: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int
)

@Composable
fun JeuxScreen(isWideLayout: Boolean) {
    val palette = LiliTheme.colors
    val isTv = LocalLiliDeviceType.current == LiliDeviceType.ANDROID_TV
    val questions = remember {
        listOf(
            QuizQuestion("Cinéma", "Quelle résolution correspond au format 8K UHD ?", listOf("3840 × 2160", "7680 × 4320", "1920 × 1080", "2560 × 1440"), 1),
            QuizQuestion("Sport", "Combien de joueurs composent une équipe de football sur le terrain ?", listOf("9", "10", "11", "12"), 2),
            QuizQuestion("Culture & Islam", "Combien de sourates compte le Saint Coran ?", listOf("99", "110", "114", "120"), 2),
            QuizQuestion("Cinéma", "Quel réalisateur a signé « Inception » et « Interstellar » ?", listOf("Denis Villeneuve", "Christopher Nolan", "Ridley Scott", "James Cameron"), 1),
            QuizQuestion("Sciences", "Quelle planète du système solaire possède les anneaux les plus célèbres ?", listOf("Jupiter", "Mars", "Saturne", "Neptune"), 2),
            QuizQuestion("Sport", "Dans quel pays s'est déroulée la Coupe du Monde 2022 ?", listOf("Qatar", "France", "Brésil", "Espagne"), 0)
        )
    }

    var currentIdx by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var chosenIdx by remember { mutableIntStateOf(-1) }
    var finished by remember { mutableStateOf(false) }

    val padH = if (isTv) 40.dp else if (isWideLayout) 28.dp else 16.dp
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = padH, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Lili3DStageBanner(
                backdropRes = R.drawable.bg3d_gaming,
                shape = RoundedCornerShape(28.dp),
                accentTint = palette.secondaryLight,
                scrimStrength = 0.82f
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(if (isTv) 24.dp else 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Lili3DOrbIcon(icon = Icons.Rounded.SportsEsports, size = if (isTv) 52.dp else 44.dp, accentColor = palette.secondaryLight)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ARÈNE JEUX & QUIZ 3D", style = if (isTv) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium, color = palette.primarySoft, fontWeight = FontWeight.Bold)
                        Text("Cinéma, Sport, Sciences & Culture — télécommande TV & tactile.", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    }
                    Lili3DPrismPanel(shape = RoundedCornerShape(99.dp), accentColor = palette.primary) {
                        Text("Score : $score", color = palette.primarySoft, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                    }
                }
            }
        }

        item {
            Lili3DPrismPanel(
                shape = RoundedCornerShape(24.dp),
                accentColor = palette.secondaryLight,
                elevation = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (finished) {
                        Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = palette.primary, modifier = Modifier.size(44.dp))
                        Text("Partie terminée ! Score : $score / ${questions.size}", style = MaterialTheme.typography.headlineMedium, color = palette.primary)
                        Button(
                            onClick = {
                                currentIdx = 0
                                score = 0
                                chosenIdx = -1
                                finished = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.background),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Rejouer", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        val q = questions[currentIdx]
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Question ${currentIdx + 1}/${questions.size} • ${q.category}", style = MaterialTheme.typography.labelLarge, color = palette.primary)
                            Text("Score : $score", style = MaterialTheme.typography.labelLarge, color = palette.primarySoft, fontWeight = FontWeight.Bold)
                        }
                        Text(q.question, style = MaterialTheme.typography.headlineMedium, color = palette.primarySoft)

                        q.options.forEachIndexed { idx, opt ->
                            val isChosen = chosenIdx == idx
                            val isCorrect = idx == q.correctIndex
                            val bg = when {
                                chosenIdx < 0 -> palette.surfaceGlass
                                isCorrect -> palette.successBadge.copy(alpha = 0.25f)
                                isChosen -> palette.liveBadge.copy(alpha = 0.25f)
                                else -> palette.surfaceGlass
                            }
                            Surface(
                                color = bg,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liliFocusableCard(
                                        shape = RoundedCornerShape(12.dp),
                                        onClick = {
                                            if (chosenIdx < 0) {
                                                chosenIdx = idx
                                                if (idx == q.correctIndex) score++
                                            }
                                        }
                                    )
                            ) {
                                Text(
                                    text = "${'A' + idx}. $opt",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.primarySoft,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }

                        if (chosenIdx >= 0) {
                            Button(
                                onClick = {
                                    if (currentIdx + 1 < questions.size) {
                                        currentIdx++
                                        chosenIdx = -1
                                    } else {
                                        finished = true
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.background),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(if (currentIdx + 1 < questions.size) "Question suivante" else "Voir le résultat", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FamilleScreen(
    allVod: List<VodItemEntity>,
    watchHistory: List<WatchHistoryEntity>,
    favorites: List<FavoriteEntity>,
    parentalEnabled: Boolean,
    isWideLayout: Boolean,
    onOpenVodDetail: (VodItemEntity) -> Unit,
    onPlayHistory: (WatchHistoryEntity) -> Unit,
    onPlayFavorite: (FavoriteEntity) -> Unit,
    onOpenKids: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LiliTheme.colors
    val isTv = LocalLiliDeviceType.current == LiliDeviceType.ANDROID_TV
    val familyVod = remember(allVod) { allVod.filter { !it.isAdult } }
    val safeHistory = remember(watchHistory) { watchHistory }
    val safeFavs = remember(favorites) { favorites.filter { !it.isAdult } }

    val padH = if (isTv) 40.dp else if (isWideLayout) 28.dp else 16.dp
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = padH, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Lili3DStageBanner(
                backdropRes = R.drawable.bg3d_kids,
                shape = RoundedCornerShape(28.dp),
                accentTint = palette.primary,
                scrimStrength = 0.82f
            ) {
                Column(modifier = Modifier.padding(if (isTv) 24.dp else 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Lili3DOrbIcon(icon = Icons.Rounded.FamilyRestroom, size = if (isTv) 50.dp else 42.dp, accentColor = palette.primary)
                        Column {
                            Text("SALON FAMILLE 3D", style = if (isTv) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium, color = palette.primarySoft, fontWeight = FontWeight.Bold)
                            Text("Sélection tous publics, reprise de lecture et contrôle parental.", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onOpenKids,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.background),
                            shape = RoundedCornerShape(99.dp)
                        ) {
                            Icon(Icons.Rounded.ChildCare, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Ouvrir Kids", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = onOpenSettings, border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.6f))) {
                            Icon(Icons.Rounded.FamilyRestroom, contentDescription = null, tint = palette.primary)
                            Spacer(Modifier.width(6.dp))
                            Text(if (parentalEnabled) "PIN Parental Actif" else "Configurer PIN", color = palette.primarySoft)
                        }
                    }
                }
            }
        }
        if (safeHistory.isNotEmpty()) {
            item {
                Text("Reprendre en famille", style = MaterialTheme.typography.titleLarge, color = palette.primary)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(safeHistory.take(10), key = { it.itemKey }) { h ->
                        Surface(
                            color = palette.surfaceGlass,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.width(210.dp).liliFocusableCard(shape = RoundedCornerShape(14.dp), onClick = { onPlayHistory(h) })
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.History, contentDescription = null, tint = palette.primary)
                                Text(h.title, color = palette.primarySoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        if (safeFavs.isNotEmpty()) {
            item {
                Text("Favoris Tous Publics", style = MaterialTheme.typography.titleLarge, color = palette.primary)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(safeFavs.take(10), key = { it.itemKey }) { f ->
                        Surface(
                            color = palette.surfaceGlass,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.width(210.dp).liliFocusableCard(shape = RoundedCornerShape(14.dp), onClick = { onPlayFavorite(f) })
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Favorite, contentDescription = null, tint = palette.primary)
                                Text(f.title, color = palette.primarySoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        if (familyVod.isNotEmpty()) {
            item {
                Text("Sélection Cinéma & Séries Tous Publics", style = MaterialTheme.typography.titleLarge, color = palette.primary)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(familyVod.take(16), key = { it.id }) { vod ->
                        CinemaPosterCard(item = vod, isLocked = false, width = 148.dp, onClick = { onOpenVodDetail(vod) })
                    }
                }
            }
        }
    }
}
