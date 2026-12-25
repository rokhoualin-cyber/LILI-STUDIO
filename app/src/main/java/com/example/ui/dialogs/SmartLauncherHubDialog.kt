package com.example.ui.dialogs

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import java.io.File
import java.io.FileOutputStream
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ChannelEntity
import com.example.data.local.VodItemEntity
import com.example.data.preferences.UserSettings
import com.example.data.smart.AppFolder
import com.example.data.smart.InstalledAppInfo
import com.example.data.smart.SmartLauncherHelper
import com.example.ui.components.liliFocusableCard
import com.example.ui.theme.LiliTheme
import kotlinx.coroutines.launch

@Composable
fun SmartLauncherHubDialog(
    settings: UserSettings,
    channels: List<ChannelEntity>,
    vodItems: List<VodItemEntity>,
    onPlayChannel: (ChannelEntity) -> Unit,
    onOpenVod: (VodItemEntity) -> Unit,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onToggleFavoriteApp: (String) -> Unit,
    onToggleHiddenApp: (String) -> Unit,
    onToggleLockedApp: (String) -> Unit,
    onSaveFolders: (List<AppFolder>) -> Unit,
    onSwitchProfile: (String) -> Unit,
    onAddProfile: (String, Boolean) -> Unit,
    onExportBackup: () -> String,
    onImportBackup: (String) -> Unit,
    onResetSettings: () -> Unit,
    onTriggerScreensaver: () -> Unit,
    onReplayIntro: () -> Unit,
    onSetScreensaverEnabled: (Boolean, Int) -> Unit,
    onSetRecommendationsEnabled: (Boolean) -> Unit,
    onSetEpisodeRemindersEnabled: (Boolean) -> Unit,
    currentSectionKey: String = "ACCUEIL",
    onSetBackdropMotionEnabled: (Boolean) -> Unit = {},
    onSetSectionFixedBackdrop: (String, Int?) -> Unit = { _, _ -> },
    onSetCustomBackdropUri: (String?) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LiliTheme.colors
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var memorySnapshot by remember { mutableStateOf(SmartLauncherHelper.readMemoryAndStorage(context)) }
    var backupJsonText by remember { mutableStateOf("") }
    var showCleanConfirm by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val text = matches?.firstOrNull().orEmpty()
            if (text.isNotBlank()) searchQuery = text
        }
    }

    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val dest = File(context.filesDir, "custom_backdrop_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { output -> input.copyTo(output) }
                }
                if (dest.exists() && dest.length() > 0L) {
                    onSetCustomBackdropUri(dest.toURI().toString())
                    Toast.makeText(context, "Fond personnalisé enregistré.", Toast.LENGTH_SHORT).show()
                }
            }.onFailure {
                Toast.makeText(context, "Impossible de lire l'image sélectionnée.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        installedApps = SmartLauncherHelper.loadInstalledApps(context)
        memorySnapshot = SmartLauncherHelper.readMemoryAndStorage(context)
    }

    val tabTitles = listOf("Recherche", "Apps", "Profils", "Contrôle")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.2.dp, palette.primary.copy(alpha = 0.6f)),
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 780.dp)
                .fillMaxWidth()
                .testTag("smart_launcher_hub_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Centre Smart LILI8K",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.primary,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = palette.primary)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tabTitles.forEachIndexed { idx, title ->
                        val selected = activeTab == idx
                        Surface(
                            color = if (selected) palette.primary else palette.surfaceGlass,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .liliFocusableCard(
                                    shape = RoundedCornerShape(12.dp),
                                    onClick = { activeTab = idx }
                                )
                        ) {
                            Text(
                                text = title,
                                color = if (selected) palette.background else palette.primarySoft,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
                            )
                        }
                    }
                }

                when (activeTab) {
                    0 -> HubSearchTab(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        onStartVoiceSearch = {
                            runCatching {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Rechercher sur LILI8K")
                                }
                                voiceLauncher.launch(intent)
                            }.onFailure {
                                Toast.makeText(context, "Recherche vocale indisponible : utilisez le clavier.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        channels = channels,
                        vodItems = vodItems,
                        onPlayChannel = {
                            onDismiss()
                            onPlayChannel(it)
                        },
                        onOpenVod = {
                            onDismiss()
                            onOpenVod(it)
                        }
                    )
                    1 -> HubAppsTab(
                        installedApps = installedApps,
                        settings = settings,
                        onLaunchApp = onLaunchApp,
                        onToggleFavorite = onToggleFavoriteApp,
                        onToggleHidden = onToggleHiddenApp,
                        onToggleLocked = onToggleLockedApp,
                        onSaveFolders = onSaveFolders
                    )
                    2 -> HubProfilesTab(
                        settings = settings,
                        onSwitchProfile = onSwitchProfile,
                        onAddProfile = onAddProfile
                    )
                    else -> HubControlTab(
                        settings = settings,
                        memorySnapshot = memorySnapshot,
                        backupJsonText = backupJsonText,
                        onBackupTextChange = { backupJsonText = it },
                        onExportBackup = {
                            backupJsonText = onExportBackup()
                            Toast.makeText(context, "Sauvegarde JSON générée.", Toast.LENGTH_SHORT).show()
                        },
                        onImportBackup = onImportBackup,
                        onRequestCleanCache = { showCleanConfirm = true },
                        onRequestResetSettings = { showResetConfirm = true },
                        onTriggerScreensaver = {
                            onDismiss()
                            onTriggerScreensaver()
                        },
                        onReplayIntro = {
                            onDismiss()
                            onReplayIntro()
                        },
                        onSetScreensaverEnabled = onSetScreensaverEnabled,
                        onSetRecommendationsEnabled = onSetRecommendationsEnabled,
                        onSetEpisodeRemindersEnabled = onSetEpisodeRemindersEnabled,
                        currentSectionKey = currentSectionKey,
                        onSetBackdropMotionEnabled = onSetBackdropMotionEnabled,
                        onSetSectionFixedBackdrop = onSetSectionFixedBackdrop,
                        onPickCustomBackdrop = {
                            wallpaperPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onClearCustomBackdrop = {
                            onSetCustomBackdropUri(null)
                            Toast.makeText(context, "Fond personnalisé retiré.", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }

    if (showCleanConfirm) {
        AlertDialog(
            onDismissRequest = { showCleanConfirm = false },
            containerColor = palette.surface,
            title = { Text("Nettoyer le cache ?", color = palette.primary) },
            text = { Text("Seuls les fichiers temporaires et miniatures en cache seront supprimés. Vos abonnements et favoris resteront intacts.") },
            confirmButton = {
                Button(
                    onClick = {
                        showCleanConfirm = false
                        scope.launch {
                            val freedMb = SmartLauncherHelper.clearAppCacheSafely(context)
                            memorySnapshot = SmartLauncherHelper.readMemoryAndStorage(context)
                            Toast.makeText(context, String.format("Cache nettoyé (%.1f Mo libérés).", freedMb), Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.background)
                ) { Text("Confirmer") }
            },
            dismissButton = {
                TextButton(onClick = { showCleanConfirm = false }) { Text("Annuler", color = palette.primary) }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = palette.surface,
            title = { Text("Réinitialiser les préférences ?", color = palette.primary) },
            text = { Text("Les thèmes, dossiers et options d'affichage reviendront par défaut. Vos abonnements IPTV, chaînes et PIN restent conservés.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetSettings()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.liveBadge, contentColor = palette.textPrimary)
                ) { Text("Réinitialiser") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Annuler", color = palette.primary) }
            }
        )
    }
}
