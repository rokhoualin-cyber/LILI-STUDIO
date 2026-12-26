package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.data.local.SubscriptionEntity
import com.example.data.model.BufferProfile
import com.example.data.preferences.UserSettings
import com.example.ui.components.Lili3DOrbIcon
import com.example.ui.components.Lili3DPrismPanel
import com.example.ui.components.Lili3DStageBanner
import com.example.ui.components.LiliBackdrops
import com.example.ui.components.LiliSectionHeader
import com.example.ui.components.lili3dTiltCard
import com.example.ui.components.liliFocusableCard
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType
import com.example.ui.theme.PhoneBackdropStyle
import com.example.ui.theme.PhoneColorPreset

@Composable
fun ParametresScreen(
    subscriptions: List<SubscriptionEntity>,
    userSettings: UserSettings,
    isWideLayout: Boolean,
    isCheckingUpdate: Boolean = false,
    onAddSubscription: () -> Unit,
    onEditSubscription: (SubscriptionEntity) -> Unit,
    onOpenQrOnboarding: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onLoadPublicDemo: () -> Unit,
    onSyncSubscription: (Long) -> Unit,
    onSetActiveSubscription: (Long) -> Unit,
    onShareSubscriptionQr: (SubscriptionEntity) -> Unit,
    onDeleteSubscription: (Long) -> Unit,
    onToggleParentalEnabled: (Boolean) -> Unit,
    onOpenPinSetup: () -> Unit,
    onClearParentalPin: () -> Unit,
    onToggleLockAdult: (Boolean) -> Unit,
    onToggleLockSettings: (Boolean) -> Unit,
    onSetBackdropInterval: (Int) -> Unit,
    onSetPhoneBackdropInterval: (Int) -> Unit,
    onSetPhoneColorPreset: (PhoneColorPreset) -> Unit,
    onSetPhoneBackdropStyle: (PhoneBackdropStyle) -> Unit,
    onSetBufferProfile: (BufferProfile) -> Unit,
    onToggleHardwareDecoding: (Boolean) -> Unit,
    onToggleAutoUpdates: (Boolean) -> Unit = {},
    onCheckUpdates: () -> Unit = {},
    onOpenSmartHub: () -> Unit = {},
    onTriggerScreensaver: () -> Unit = {},
    onReplayIntro: () -> Unit = {},
    onClearWatchHistory: () -> Unit = {},
    onResetPreferences: () -> Unit = {},
    onSetSectionFixedBackdrop: (String, Int?) -> Unit = { _, _ -> },
    onSetBackdropMotionEnabled: (Boolean) -> Unit = {}
) {
    val palette = LiliTheme.colors
    val deviceType = LocalLiliDeviceType.current
    val isTv = deviceType == LiliDeviceType.ANDROID_TV
    val horizontalPad = when {
        isTv -> 40.dp
        isWideLayout -> 28.dp
        else -> 16.dp
    }
    var pendingDeleteSubscription by remember { mutableStateOf<SubscriptionEntity?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(
            horizontal = horizontalPad,
            vertical = 12.dp
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Lili3DStageBanner(
                backdropRes = R.drawable.bg3d_gaming,
                shape = RoundedCornerShape(28.dp),
                accentTint = palette.secondaryLight,
                scrimStrength = 0.85f,
                modifier = Modifier
                    .widthIn(max = 980.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(if (isTv) 24.dp else 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Lili3DOrbIcon(icon = Icons.Rounded.Settings, size = if (isTv) 52.dp else 44.dp, accentColor = palette.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PARAMÈTRES & DÉCORS 3D",
                            style = if (isTv) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
                            color = palette.primarySoft,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Abonnements IPTV, QR Code, galerie 3D (72 mondes), contrôle parental et lecteur.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                    if (subscriptions.isNotEmpty()) {
                        Lili3DPrismPanel(shape = RoundedCornerShape(99.dp), accentColor = palette.primary) {
                            Text("${subscriptions.size} abo", color = palette.primarySoft, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                        }
                    }
                }
            }
        }

        // Galerie 3D de Fonds Cinématiques (12 nouveaux mondes WebP + Auto-Rotation)
        item {
            val activeAccueilIdx = userSettings.sectionFixedBackdrops["ACCUEIL"]
            Lili3DPrismPanel(
                shape = RoundedCornerShape(24.dp),
                accentColor = palette.primary,
                elevation = 12.dp,
                modifier = Modifier
                    .widthIn(max = 980.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Galerie des Fonds 3D (${LiliBackdrops.gallery.size} mondes)",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.primarySoft,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Choisissez un décor 3D fixe pour l'Accueil ou activez la rotation automatique.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Surface(
                            color = if (activeAccueilIdx == null) palette.primary else palette.surface,
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier
                                .liliFocusableCard(
                                    shape = RoundedCornerShape(99.dp),
                                    onClick = { onSetSectionFixedBackdrop("ACCUEIL", null) }
                                )
                                .testTag("backdrop_picker_auto")
                        ) {
                            Text(
                                text = if (activeAccueilIdx == null) "Auto ✓" else "Auto-Rotation",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (activeAccueilIdx == null) palette.background else palette.primarySoft,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                            )
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(LiliBackdrops.pack3dWebp, key = { it.index }) { item ->
                            val selected = activeAccueilIdx == item.index
                            Box(
                                modifier = Modifier
                                    .width(172.dp)
                                    .height(102.dp)
                                    .lili3dTiltCard(
                                        shape = RoundedCornerShape(16.dp),
                                        focusedScale = 1.05f,
                                        unfocusedBorderColor = if (selected) palette.primary else palette.secondaryLight.copy(alpha = 0.35f),
                                        onClick = { onSetSectionFixedBackdrop("ACCUEIL", item.index) }
                                    )
                                    .testTag("backdrop_pick_${item.index}")
                            ) {
                                AsyncImage(
                                    model = item.resId,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, palette.background.copy(alpha = 0.88f))
                                            )
                                        )
                                )
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(7.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(palette.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Actif", tint = palette.background, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(9.dp)
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.primarySoft,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.pack,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    SettingsToggleRow(
                        title = "Mouvement cinématique des décors 3D",
                        subtitle = "Effet Ken Burns doux & particules (mis en pause automatiquement en arrière-plan)",
                        checked = userSettings.backdropMotionEnabled,
                        onCheckedChange = onSetBackdropMotionEnabled
                    )
                }
            }
        }

        // Actions Abonnements & QR
        item {
            Surface(
                color = palette.surfaceGlassElevated.copy(alpha = 0.90f),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(
                    1.dp,
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(palette.primary.copy(alpha = 0.65f), palette.secondaryLight.copy(alpha = 0.40f))
                    )
                ),
                modifier = Modifier
                    .widthIn(max = 980.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Abonnements IPTV",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.primary
                    )
                    Text(
                        text = "Xtream • M3U / M3U8 • Stalker / MAG / MAC • OTT / STB / autres formats. Le dernier ajouté devient actif ; les précédents restent enregistrés.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onAddSubscription,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.background
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_add_subscription")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Ajouter", fontWeight = FontWeight.Bold, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = onOpenQrOnboarding,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_qr_receive")
                        ) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = palette.primary)
                            Spacer(Modifier.width(6.dp))
                            Text("QR Téléphone", maxLines = 1)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenQrScanner,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_qr_scan")
                        ) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = palette.primary)
                            Spacer(Modifier.width(6.dp))
                            Text("Scanner QR", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = onLoadPublicDemo,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textSecondary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Flux Démo", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Liste des abonnements
        items(subscriptions, key = { it.id }) { sub ->
            Surface(
                color = if (sub.isActive) palette.surfaceGlassElevated.copy(alpha = 0.94f) else palette.surfaceGlass,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(
                    width = if (sub.isActive) 1.4.dp else 0.9.dp,
                    color = if (sub.isActive) palette.primary else palette.secondaryLight.copy(alpha = 0.25f)
                ),
                modifier = Modifier
                    .widthIn(max = 980.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .liliFocusableCard(
                                shape = RoundedCornerShape(12.dp),
                                unfocusedBorderColor = Color.Transparent,
                                onClick = { onSetActiveSubscription(sub.id) }
                            )
                            .padding(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = sub.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (sub.isActive) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Actif",
                                    tint = palette.successBadge
                                )
                                Text(
                                    text = "Défaut",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.successBadge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Text(
                            text = "${sub.type.labelFr} • ${sub.channelCount} chaînes • ${sub.movieCount} films • ${sub.seriesCount} séries",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        if (sub.type == com.example.data.model.SubscriptionType.STALKER && sub.macAddress.isNotBlank()) {
                            Text(
                                text = "Portail : ${sub.serverUrl} • MAC : ${sub.macAddress}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Statut : ${sub.status} • Exp. : ${sub.expirationDate}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary
                        )
                    }

                    IconButton(onClick = { onEditSubscription(sub) }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Modifier", tint = palette.primarySoft)
                    }
                    IconButton(onClick = { onSyncSubscription(sub.id) }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Actualiser", tint = palette.primary)
                    }
                    IconButton(onClick = { onShareSubscriptionQr(sub) }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Partager via QR", tint = palette.textPrimary)
                    }
                    IconButton(onClick = { pendingDeleteSubscription = sub }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer", tint = palette.liveBadge)
                    }
                }
            }
        }

        // Phone Appearance & Background Settings
        if (deviceType == LiliDeviceType.PHONE) {
            item {
                Surface(
                    color = palette.surfaceGlass,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .widthIn(max = 980.dp)
                        .fillMaxWidth()
                        .testTag("phone_appearance_section")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = palette.primary)
                            Text(
                                text = "Apparence Téléphone",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.primary
                            )
                        }
                        Text(
                            text = "Couleurs et arrière-plans rotatifs dédiés à l'interface mobile.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )

                        Text(
                            text = "Palette du téléphone",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PhoneColorPreset.entries.forEach { preset ->
                                val selected = userSettings.phoneColorPreset == preset
                                Surface(
                                    color = if (selected) palette.primary.copy(alpha = 0.16f) else palette.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, if (selected) palette.primary else palette.borderSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .liliFocusableCard(
                                            shape = RoundedCornerShape(12.dp),
                                            onClick = { onSetPhoneColorPreset(preset) }
                                        )
                                        .testTag("phone_preset_${preset.name}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(preset.labelFr, color = palette.textPrimary, style = MaterialTheme.typography.bodyLarge)
                                        if (selected) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = palette.primary)
                                        }
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Arrière-plan du téléphone",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PhoneBackdropStyle.entries.forEach { style ->
                                val selected = userSettings.phoneBackdropStyle == style
                                Surface(
                                    color = if (selected) palette.primary else palette.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .liliFocusableCard(
                                            shape = RoundedCornerShape(10.dp),
                                            onClick = { onSetPhoneBackdropStyle(style) }
                                        )
                                        .testTag("phone_backdrop_${style.name}")
                                ) {
                                    Text(
                                        text = style.labelFr,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) palette.background else palette.textPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Rotation automatique des fonds",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30 to "30 s", 60 to "60 s", 120 to "2 min").forEach { (sec, label) ->
                                val selected = userSettings.phoneBackdropRotationSeconds == sec
                                Surface(
                                    color = if (selected) palette.primary else palette.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.liliFocusableCard(
                                        shape = RoundedCornerShape(10.dp),
                                        onClick = { onSetPhoneBackdropInterval(sec) }
                                    )
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) palette.background else palette.textPrimary,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Contrôle Parental (PIN)
        item {
            Surface(
                color = palette.surfaceGlass,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                    .widthIn(max = 980.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = palette.primary)
                        Text(
                            text = "Contrôle Parental (Code PIN)",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.primary
                        )
                    }

                    SettingsToggleRow(
                        title = "Activer le contrôle parental",
                        subtitle = if (userSettings.hasParentalPin) "Code PIN à 4 chiffres configuré" else "Définissez un code PIN pour verrouiller les catégories sensibles",
                        checked = userSettings.parentalEnabled,
                        onCheckedChange = onToggleParentalEnabled
                    )

                    if (userSettings.parentalEnabled) {
                        SettingsToggleRow(
                            title = "Verrouiller les chaînes et VOD 18+",
                            subtitle = "Demander le code PIN avant la lecture de contenus adultes",
                            checked = userSettings.lockAdultContent,
                            onCheckedChange = onToggleLockAdult
                        )
                        SettingsToggleRow(
                            title = "Protéger l'accès aux Paramètres",
                            subtitle = "Exiger le code PIN pour modifier les abonnements",
                            checked = userSettings.lockSettings,
                            onCheckedChange = onToggleLockSettings
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenPinSetup,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("settings_pin_setup")
                        ) {
                            Text(if (userSettings.hasParentalPin) "Modifier le code PIN" else "Définir un code PIN")
                        }

                        if (userSettings.hasParentalPin) {
                            OutlinedButton(
                                onClick = onClearParentalPin,
                                border = BorderStroke(1.dp, palette.liveBadge.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.liveBadge),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Supprimer PIN")
                            }
                        }
                    }
                }
            }
        }

        // Expérience Cinéma & Lecteur ExoPlayer
        item {
            Surface(
                color = palette.surfaceGlass,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                    .widthIn(max = 980.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Cinéma & Lecture Vidéo",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.primary
                    )

                    if (deviceType != LiliDeviceType.PHONE) {
                        Text(
                            text = "Rotation des 72 fonds cinématiques 3D & HD (12 décors 3D WebP + 60 mondes HD)",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30 to "30 s", 60 to "60 s", 120 to "2 min").forEach { (sec, label) ->
                                val selected = userSettings.backdropRotationSeconds == sec
                                Surface(
                                    color = if (selected) palette.primary else palette.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.liliFocusableCard(
                                        shape = RoundedCornerShape(10.dp),
                                        onClick = { onSetBackdropInterval(sec) }
                                    )
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) palette.background else palette.textPrimary,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Profil de mise en mémoire tampon",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BufferProfile.entries.forEach { profile ->
                            val selected = userSettings.bufferProfile == profile
                            Surface(
                                color = if (selected) palette.primary.copy(alpha = 0.16f) else palette.surface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (selected) palette.primary else palette.borderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liliFocusableCard(
                                        shape = RoundedCornerShape(12.dp),
                                        onClick = { onSetBufferProfile(profile) }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(profile.labelFr, color = palette.textPrimary, style = MaterialTheme.typography.bodyLarge)
                                    if (selected) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = palette.primary)
                                    }
                                }
                            }
                        }
                    }

                    SettingsToggleRow(
                        title = "Accélération matérielle vidéo",
                        subtitle = "Optimisée pour les flux HEVC / 4K / 8K sur Android TV",
                        checked = userSettings.hardwareDecoding,
                        onCheckedChange = onToggleHardwareDecoding
                    )
                }
            }
        }

        // Mises à jour de l'application & Ville Islam/Ramadan
        item {
            Surface(
                color = palette.surfaceGlass,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                    .widthIn(max = 980.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = palette.primary)
                        Text(
                            text = "Mises à jour LILI8K",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.primary
                        )
                    }
                    Text(
                        text = "Version installée : v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE}) — Vos abonnements et favoris sont conservés lors de toute mise à jour.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                    SettingsToggleRow(
                        title = "Vérification automatique des mises à jour",
                        subtitle = "Contrôler les nouvelles versions publiées au lancement",
                        checked = userSettings.autoCheckUpdates,
                        onCheckedChange = onToggleAutoUpdates
                    )
                    Button(
                        onClick = onCheckUpdates,
                        enabled = !isCheckingUpdate,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.background
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        if (isCheckingUpdate) {
                            CircularProgressIndicator(color = palette.background, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Vérifier les mises à jour", fontWeight = FontWeight.Bold)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.NightlightRound, contentDescription = null, tint = palette.primary)
                        Text(
                            text = "Ville Islam & Ramadan : ${userSettings.selectedCity} (${userSettings.selectedCountry})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.primarySoft
                        )
                    }
                }
            }
        }

        // Espace Smart Launcher & Maintenance
        item {
            Surface(
                color = palette.surfaceGlass,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                    .widthIn(max = 980.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Centre Smart Launcher & Maintenance",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.primary
                    )
                    Text(
                        text = "Dossiers d'apps, profils, recherche vocale, économiseur, sauvegarde JSON et nettoyage sûr.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenSmartHub,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.background),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Ouvrir Centre Smart", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onTriggerScreensaver,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Économiseur")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onReplayIntro,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Rejouer Intro 3D")
                        }
                        OutlinedButton(
                            onClick = onClearWatchHistory,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Effacer historique")
                        }
                    }
                    OutlinedButton(
                        onClick = onResetPreferences,
                        border = BorderStroke(1.dp, palette.liveBadge.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.liveBadge),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Réinitialiser réglages (abonnements conservés)")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    pendingDeleteSubscription?.let { subToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSubscription = null },
            containerColor = palette.surface,
            titleContentColor = palette.primary,
            textContentColor = palette.textPrimary,
            title = { Text("Supprimer l'abonnement ?") },
            text = {
                Text("Confirmez-vous la suppression définitive de « ${subToDelete.name} » et de ses chaînes synchronisées ?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSubscription(subToDelete.id)
                        pendingDeleteSubscription = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.liveBadge, contentColor = palette.textPrimary)
                ) {
                    Text("Supprimer", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSubscription = null }) {
                    Text("Annuler", color = palette.primary)
                }
            }
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LiliTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.background,
                checkedTrackColor = palette.primary,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.surface
            )
        )
    }
}
