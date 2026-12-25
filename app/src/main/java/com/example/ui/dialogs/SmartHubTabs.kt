package com.example.ui.dialogs

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.ui.components.LiliBackdrops
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ChannelEntity
import com.example.data.local.VodItemEntity
import com.example.data.preferences.UserSettings
import com.example.data.smart.AppFolder
import com.example.data.smart.InstalledAppInfo
import com.example.data.smart.SmartLauncherHelper
import com.example.data.smart.SystemMemorySnapshot
import com.example.ui.components.liliFocusableCard
import com.example.ui.theme.LiliTheme
import java.util.Locale

@Composable
fun HubSearchTab(
    query: String,
    onQueryChange: (String) -> Unit,
    onStartVoiceSearch: () -> Unit,
    channels: List<ChannelEntity>,
    vodItems: List<VodItemEntity>,
    onPlayChannel: (ChannelEntity) -> Unit,
    onOpenVod: (VodItemEntity) -> Unit
) {
    val palette = LiliTheme.colors
    val q = query.trim()
    val matchedChannels = remember(channels, q) {
        if (q.isEmpty()) emptyList()
        else channels.filter {
            it.name.contains(q, true) || it.category.contains(q, true)
        }.take(16)
    }
    val matchedVod = remember(vodItems, q) {
        if (q.isEmpty()) emptyList()
        else vodItems.filter {
            it.title.contains(q, true) || it.genre.contains(q, true) || it.year.contains(q, true)
        }.take(20)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Chaîne, film, série, genre, année...", color = palette.textSecondary) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.primary) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.primary,
                    unfocusedBorderColor = palette.borderSubtle,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary
                ),
                modifier = Modifier.weight(1f).testTag("hub_search_input")
            )
            Surface(
                color = palette.primary,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .size(52.dp)
                    .liliFocusableCard(
                        shape = RoundedCornerShape(14.dp),
                        onClick = onStartVoiceSearch
                    )
                    .testTag("hub_voice_search_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Recherche vocale",
                    tint = palette.background,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().height(310.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (q.isEmpty()) {
                item {
                    Text(
                        text = "Saisissez un mot-clé ou utilisez le micro pour chercher instantanément dans tout votre catalogue.",
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else if (matchedChannels.isEmpty() && matchedVod.isEmpty()) {
                item {
                    Text(
                        text = "Aucun résultat pour « $q ».",
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            if (matchedChannels.isNotEmpty()) {
                item {
                    Text("Chaînes (${matchedChannels.size})", color = palette.primary, style = MaterialTheme.typography.labelLarge)
                }
                items(matchedChannels, key = { "ch_${it.id}" }) { ch ->
                    Surface(
                        color = palette.surfaceGlass,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .liliFocusableCard(shape = RoundedCornerShape(12.dp), onClick = { onPlayChannel(ch) })
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.name, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(ch.category, color = palette.textSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                            Text("LIVE", color = palette.primary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            if (matchedVod.isNotEmpty()) {
                item {
                    Text("Films & Séries (${matchedVod.size})", color = palette.primary, style = MaterialTheme.typography.labelLarge)
                }
                items(matchedVod, key = { "vod_${it.id}" }) { item ->
                    Surface(
                        color = palette.surfaceGlass,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .liliFocusableCard(shape = RoundedCornerShape(12.dp), onClick = { onOpenVod(item) })
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOf(item.year, item.genre).filter { it.isNotBlank() }.joinToString(" • "),
                                    color = palette.textSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(item.mediaType.name, color = palette.primarySoft, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HubAppsTab(
    installedApps: List<InstalledAppInfo>,
    settings: UserSettings,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleHidden: (String) -> Unit,
    onToggleLocked: (String) -> Unit,
    onSaveFolders: (List<AppFolder>) -> Unit
) {
    val palette = LiliTheme.colors
    var selectedCategory by remember { mutableStateOf("Toutes") }
    var showHidden by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    val autoCategories = remember(installedApps) {
        listOf("Toutes", "Favoris", "Récentes") +
            installedApps.map { it.category }.distinct().sorted() +
            settings.customFolders.map { it.name }
    }

    val filteredApps = remember(installedApps, settings, selectedCategory, showHidden) {
        val base = if (showHidden) installedApps else installedApps.filterNot { it.packageName in settings.hiddenApps }
        when (selectedCategory) {
            "Toutes" -> base
            "Favoris" -> base.filter { it.packageName in settings.favoriteApps }
            "Récentes" -> settings.recentApps.mapNotNull { pkg -> base.firstOrNull { it.packageName == pkg } }
            else -> {
                val custom = settings.customFolders.firstOrNull { it.name == selectedCategory }
                if (custom != null) base.filter { it.packageName in custom.packageNames }
                else base.filter { it.category == selectedCategory }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(autoCategories, key = { it }) { cat ->
                val selected = cat == selectedCategory
                Surface(
                    color = if (selected) palette.primary else palette.surfaceGlass,
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier.liliFocusableCard(
                        shape = RoundedCornerShape(99.dp),
                        onClick = { selectedCategory = cat }
                    )
                ) {
                    Text(
                        text = cat,
                        color = if (selected) palette.background else palette.primarySoft,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = newFolderName,
                onValueChange = { newFolderName = it },
                placeholder = { Text("Nouveau dossier...", color = palette.textSecondary) },
                leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null, tint = palette.primary) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = {
                    val clean = newFolderName.trim()
                    if (clean.isNotEmpty() && settings.customFolders.none { it.name.equals(clean, true) }) {
                        val updated = settings.customFolders + AppFolder(
                            id = "folder_${System.currentTimeMillis()}",
                            name = clean,
                            packageNames = filteredApps.take(4).map { it.packageName }
                        )
                        onSaveFolders(updated)
                        newFolderName = ""
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Text("Créer")
            }
            IconButton(
                onClick = { showHidden = !showHidden },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (showHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    contentDescription = "Afficher masquées",
                    tint = palette.primary
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().height(250.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (filteredApps.isEmpty()) {
                item {
                    Text(
                        text = "Aucune application dans cette vue.",
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            items(filteredApps, key = { it.packageName }) { app ->
                val isFav = app.packageName in settings.favoriteApps
                val isHidden = app.packageName in settings.hiddenApps
                val isLocked = app.packageName in settings.lockedApps
                Surface(
                    color = palette.surfaceGlass,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .liliFocusableCard(
                                    shape = RoundedCornerShape(8.dp),
                                    onClick = { onLaunchApp(app) }
                                )
                                .padding(vertical = 4.dp)
                        ) {
                            Text(app.label, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(app.category, color = palette.textSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { onToggleFavorite(app.packageName) }, modifier = Modifier.size(48.dp)) {
                            Icon(
                                if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = "Favori",
                                tint = palette.primary
                            )
                        }
                        IconButton(onClick = { onToggleLocked(app.packageName) }, modifier = Modifier.size(48.dp)) {
                            Icon(
                                if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = "Verrou PIN",
                                tint = if (isLocked) palette.liveBadge else palette.textSecondary
                            )
                        }
                        IconButton(onClick = { onToggleHidden(app.packageName) }, modifier = Modifier.size(48.dp)) {
                            Icon(
                                if (isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = "Masquer",
                                tint = palette.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HubProfilesTab(
    settings: UserSettings,
    onSwitchProfile: (String) -> Unit,
    onAddProfile: (String, Boolean) -> Unit
) {
    val palette = LiliTheme.colors
    var profileName by remember { mutableStateOf("") }
    var isKids by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxWidth().height(340.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Profils utilisateurs", color = palette.primary, style = MaterialTheme.typography.titleMedium)
        }
        items(settings.profiles, key = { it.id }) { profile ->
            val active = profile.id == settings.activeProfileId
            Surface(
                color = if (active) palette.primary.copy(alpha = 0.2f) else palette.surfaceGlass,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (active) palette.primary else palette.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .liliFocusableCard(shape = RoundedCornerShape(14.dp), onClick = { onSwitchProfile(profile.id) })
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Person, contentDescription = null, tint = palette.primary)
                        Column {
                            Text(profile.name, color = palette.textPrimary, fontWeight = FontWeight.Bold)
                            Text(if (profile.isKidsMode) "Mode Enfants" else "Profil Standard", color = palette.textSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (active) Text("Actif", color = palette.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = profileName,
                    onValueChange = { profileName = it },
                    placeholder = { Text("Nom du profil", color = palette.textSecondary) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val clean = profileName.trim()
                        if (clean.isNotEmpty()) {
                            onAddProfile(clean, isKids)
                            profileName = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.background),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Ajouter")
                }
            }
        }
        item {
            Text("Raccourcis télécommande", color = palette.primary, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            settings.remoteShortcuts.forEach { sc ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(sc.keyLabel, color = palette.primarySoft, fontWeight = FontWeight.SemiBold)
                    Text(sc.targetRouteName.replace('_', ' '), color = palette.textSecondary)
                }
            }
        }
    }
}

@Composable
fun HubControlTab(
    settings: UserSettings,
    memorySnapshot: SystemMemorySnapshot,
    backupJsonText: String,
    onBackupTextChange: (String) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: (String) -> Unit,
    onRequestCleanCache: () -> Unit,
    onRequestResetSettings: () -> Unit,
    onTriggerScreensaver: () -> Unit,
    onReplayIntro: () -> Unit,
    onSetScreensaverEnabled: (Boolean, Int) -> Unit,
    onSetRecommendationsEnabled: (Boolean) -> Unit,
    onSetEpisodeRemindersEnabled: (Boolean) -> Unit,
    currentSectionKey: String = "ACCUEIL",
    onSetBackdropMotionEnabled: (Boolean) -> Unit = {},
    onSetSectionFixedBackdrop: (String, Int?) -> Unit = { _, _ -> },
    onPickCustomBackdrop: () -> Unit = {},
    onClearCustomBackdrop: () -> Unit = {}
) {
    val context = LocalContext.current
    val palette = LiliTheme.colors

    LazyColumn(
        modifier = Modifier.fillMaxWidth().height(340.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = palette.surfaceGlass,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Memory, contentDescription = null, tint = palette.primary)
                        Text("Mémoire & Stockage", color = palette.primary, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = String.format(
                            Locale.FRANCE,
                            "RAM : %d / %d Mo • Cache : %.1f Mo • Libre : %.1f / %.1f Go",
                            memorySnapshot.usedRamMb,
                            memorySnapshot.totalRamMb,
                            memorySnapshot.cacheSizeMb,
                            memorySnapshot.freeStorageGb,
                            memorySnapshot.totalStorageGb
                        ),
                        color = palette.textPrimary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(onClick = onRequestCleanCache, modifier = Modifier.height(48.dp)) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = palette.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("Nettoyer le cache")
                    }
                }
            }
        }

        item {
            Text("Réglages Android rapides", color = palette.primary, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val actions = listOf(
                    Triple("Wi-Fi", Icons.Rounded.Wifi, Settings.ACTION_WIFI_SETTINGS),
                    Triple("Bluetooth", Icons.Rounded.Bluetooth, Settings.ACTION_BLUETOOTH_SETTINGS),
                    Triple("Affichage", Icons.Rounded.DisplaySettings, Settings.ACTION_DISPLAY_SETTINGS),
                    Triple("Son", Icons.Rounded.VolumeUp, Settings.ACTION_SOUND_SETTINGS),
                    Triple("Système", Icons.Rounded.Settings, Settings.ACTION_SETTINGS)
                )
                items(actions, key = { it.first }) { (label, icon, action) ->
                    OutlinedButton(
                        onClick = { SmartLauncherHelper.openAndroidSetting(context, action) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(icon, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(label)
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onTriggerScreensaver, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.Rounded.NightlightRound, contentDescription = null, tint = palette.primary)
                    Spacer(Modifier.width(6.dp))
                    Text("Économiseur")
                }
                OutlinedButton(onClick = onReplayIntro, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = palette.primary)
                    Spacer(Modifier.width(6.dp))
                    Text("Intro 3D")
                }
            }
        }

        item {
            ToggleLine("Économiseur de luxe", settings.screensaverEnabled) {
                onSetScreensaverEnabled(it, settings.screensaverTimeoutMinutes)
            }
            ToggleLine("Animation des fonds (Ken Burns)", settings.backdropMotionEnabled, onSetBackdropMotionEnabled)
            ToggleLine("Recommandations locales", settings.recommendationsEnabled, onSetRecommendationsEnabled)
            ToggleLine("Rappels d'épisodes", settings.episodeRemindersEnabled, onSetEpisodeRemindersEnabled)
        }

        item {
            val activeFixed = settings.sectionFixedBackdrops[currentSectionKey]
            val presetScenes = remember {
                listOf(
                    null to "Auto (60)",
                    0 to "Cinéma",
                    10 to "Espace",
                    20 to "Nature",
                    30 to "Villes",
                    40 to "Sci-Fi",
                    50 to "Prestige"
                )
            }
            Surface(
                color = palette.surfaceGlass,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Fond de la section : ${currentSectionKey.replace('_', ' ')}",
                        color = palette.primary,
                        style = MaterialTheme.typography.titleMedium
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(presetScenes, key = { it.second }) { (sceneIdx, label) ->
                            val selected = activeFixed == sceneIdx
                            Surface(
                                color = if (selected) palette.primary.copy(alpha = 0.22f) else palette.surface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) palette.primary else palette.borderSubtle
                                ),
                                modifier = Modifier
                                    .width(92.dp)
                                    .liliFocusableCard(
                                        shape = RoundedCornerShape(12.dp),
                                        onClick = { onSetSectionFixedBackdrop(currentSectionKey, sceneIdx) }
                                    )
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(42.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (sceneIdx == null) {
                                            Icon(
                                                imageVector = Icons.Rounded.DisplaySettings,
                                                contentDescription = label,
                                                tint = palette.primary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        } else {
                                            Image(
                                                painter = painterResource(id = LiliBackdrops.backdropAt(sceneIdx)),
                                                contentDescription = label,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Text(
                                        text = label,
                                        color = if (selected) palette.primary else palette.textPrimary,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickCustomBackdrop,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("hub_pick_wallpaper_btn")
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (settings.customBackdropUri.isNullOrBlank()) "Image personnalisée" else "Changer l'image", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (!settings.customBackdropUri.isNullOrBlank()) {
                            IconButton(
                                onClick = onClearCustomBackdrop,
                                modifier = Modifier.size(48.dp).testTag("hub_clear_wallpaper_btn")
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Retirer l'image personnalisée", tint = palette.liveBadge)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Sauvegarde / Restauration JSON", color = palette.primary, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = backupJsonText,
                onValueChange = onBackupTextChange,
                placeholder = { Text("JSON de sauvegarde...", color = palette.textSecondary) },
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onExportBackup, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text("Exporter")
                }
                Button(
                    onClick = { onImportBackup(backupJsonText) },
                    enabled = backupJsonText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.background),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Importer")
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onRequestResetSettings,
                border = BorderStroke(1.dp, palette.liveBadge),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.liveBadge),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Réinitialiser préférences (garde abonnements)")
            }
        }
    }
}

@Composable
private fun ToggleLine(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    val palette = LiliTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = palette.textPrimary, style = MaterialTheme.typography.bodyMedium)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.background,
                checkedTrackColor = palette.primary
            )
        )
    }
}
