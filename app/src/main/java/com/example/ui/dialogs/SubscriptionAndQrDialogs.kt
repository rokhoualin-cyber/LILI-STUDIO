package com.example.ui.dialogs

import android.Manifest
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.SubscriptionEntity
import com.example.data.model.SubscriptionDraft
import com.example.data.model.SubscriptionType
import com.example.qr.LocalQrOnboardingServer
import com.example.qr.QrCodeUtils
import com.example.ui.components.Lili3DOrbIcon
import com.example.ui.components.liliFocusableCard
import com.example.ui.theme.LiliTheme
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun AddSubscriptionDialog(
    initialSubscription: SubscriptionEntity? = null,
    onDismiss: () -> Unit,
    onSubmit: (SubscriptionDraft) -> Unit
) {
    val palette = LiliTheme.colors
    val context = LocalContext.current
    var selectedType by remember(initialSubscription) {
        mutableStateOf(initialSubscription?.type ?: SubscriptionType.XTREAM)
    }
    var name by remember(initialSubscription) { mutableStateOf(initialSubscription?.name.orEmpty()) }
    var serverUrl by remember(initialSubscription) { mutableStateOf(initialSubscription?.serverUrl.orEmpty()) }
    var username by remember(initialSubscription) { mutableStateOf(initialSubscription?.username.orEmpty()) }
    var password by remember(initialSubscription) { mutableStateOf(initialSubscription?.password.orEmpty()) }
    var macAddress by remember(initialSubscription) {
        mutableStateOf(initialSubscription?.macAddress?.ifBlank { "00:1A:79:" } ?: "00:1A:79:")
    }
    var expirationDate by remember(initialSubscription) {
        mutableStateOf(initialSubscription?.expirationDate?.takeUnless { it == "Non renseignée" || it == "Sans expiration" || it == "Illimité" }.orEmpty())
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(
                1.1.dp,
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(palette.primary.copy(alpha = 0.72f), palette.secondaryLight.copy(alpha = 0.45f), palette.textSecondary.copy(alpha = 0.30f))
                )
            ),
            modifier = Modifier
                .padding(18.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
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
                            icon = Icons.Rounded.Tv,
                            size = 42.dp,
                            accentColor = palette.primary
                        )
                        Text(
                            text = if (initialSubscription != null) "Modifier l'abonnement" else "Ajouter un abonnement",
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.primarySoft,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = palette.textPrimary)
                    }
                }

                // Paste a complete subscription payload from the system clipboard.
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        val pasted = clipboard?.primaryClip
                            ?.takeIf { it.itemCount > 0 }
                            ?.getItemAt(0)
                            ?.coerceToText(context)
                            ?.toString()
                            .orEmpty()
                        val draft = QrCodeUtils.parseSubscriptionPayload(pasted)
                        if (draft == null) {
                            errorText = if (pasted.isBlank()) {
                                "Le presse-papiers est vide. Copiez d'abord votre lien ou vos informations IPTV."
                            } else {
                                "Format non reconnu. Collez un lien M3U/M3U8, une URL Xtream (get.php, player_api.php, xtream://), un portail Stalker avec adresse MAC, un message fournisseur, un JSON ou un lien lili8k://."
                            }
                        } else {
                            selectedType = runCatching {
                                SubscriptionType.valueOf(draft.type.uppercase())
                            }.getOrDefault(SubscriptionType.OTHER)
                            name = draft.name
                            serverUrl = draft.serverUrl
                            username = draft.username
                            password = draft.password
                            macAddress = draft.macAddress.ifBlank { "00:1A:79:" }
                            expirationDate = draft.expirationDate
                            errorText = null
                        }
                    },
                    border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.65f)),
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                        contentColor = palette.primary
                    ),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Text("Coller un abonnement (détection automatique)", fontWeight = FontWeight.SemiBold)
                }

                // Protocol selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SubscriptionType.entries.forEach { type ->
                        val active = type == selectedType
                        Surface(
                            color = if (active) palette.primary else palette.secondary.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier
                                .weight(1f)
                                .liliFocusableCard(
                                    shape = RoundedCornerShape(99.dp),
                                    unfocusedBorderColor = if (active) palette.primarySoft else palette.secondaryLight.copy(alpha = 0.32f),
                                    onClick = { selectedType = type }
                                )
                        ) {
                            Text(
                                text = when (type) {
                                    SubscriptionType.XTREAM -> "Xtream"
                                    SubscriptionType.M3U -> "M3U"
                                    SubscriptionType.M3U8 -> "M3U8"
                                    SubscriptionType.STALKER -> "Stalker"
                                    SubscriptionType.OTHER -> "OTT / STB"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) palette.background else palette.primarySoft,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 11.dp)
                            )
                        }
                    }
                }

                if (selectedType == SubscriptionType.OTHER) {
                    Text(
                        text = "OTT / STB n'est pas un protocole unique. L'application détecte automatiquement Xtream, M3U/M3U8 ou Stalker à partir du lien, des identifiants ou de l'adresse MAC. Les formats propriétaires non reconnus doivent être pris en charge séparément.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                LiliTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Nom de la liste (optionnel)",
                    placeholder = "Mon Cinéma 8K"
                )

                LiliTextField(
                    value = serverUrl,
                    onValueChange = { value ->
                        val pastedBlock = value.length - serverUrl.length > 20
                        serverUrl = value
                        if (pastedBlock) {
                            val parsed = QrCodeUtils.parseSubscriptionPayload(value)
                            if (parsed != null && parsed.serverUrl.isNotBlank() && parsed.serverUrl != value) {
                                selectedType = runCatching {
                                    SubscriptionType.valueOf(parsed.type.uppercase())
                                }.getOrDefault(selectedType)
                                if (parsed.name.isNotBlank()) name = parsed.name
                                serverUrl = parsed.serverUrl
                                if (parsed.username.isNotBlank()) username = parsed.username
                                if (parsed.password.isNotBlank()) password = parsed.password
                                if (parsed.macAddress.isNotBlank()) macAddress = parsed.macAddress
                                errorText = null
                            }
                        }
                    },
                    label = when (selectedType) {
                        SubscriptionType.XTREAM -> "URL du serveur Xtream"
                        SubscriptionType.M3U -> "Lien de la playlist M3U"
                        SubscriptionType.M3U8 -> "Lien du flux M3U8"
                        SubscriptionType.STALKER -> "URL du portail Stalker"
                        SubscriptionType.OTHER -> "URL ou lien OTT / STB / autre"
                    },
                    placeholder = when (selectedType) {
                        SubscriptionType.XTREAM -> "http://serveur.exemple:8080"
                        SubscriptionType.M3U -> "http://serveur.exemple/playlist.m3u"
                        SubscriptionType.M3U8 -> "https://exemple.com/live/stream.m3u8"
                        SubscriptionType.STALKER -> "http://portail.exemple/c/"
                        SubscriptionType.OTHER -> "http://serveur.exemple ou lien fourni"
                    }
                )

                if (selectedType == SubscriptionType.XTREAM) {
                    LiliTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = "Nom d'utilisateur",
                        placeholder = "utilisateur"
                    )
                    LiliTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = "Mot de passe",
                        placeholder = "••••••••",
                        isPassword = true
                    )
                }

                if (selectedType == SubscriptionType.STALKER || selectedType == SubscriptionType.OTHER) {
                    LiliTextField(
                        value = macAddress,
                        onValueChange = { macAddress = it },
                        label = "Adresse MAC (optionnelle)",
                        placeholder = "00:1A:79:12:34:56"
                    )
                }

                if (selectedType == SubscriptionType.OTHER) {
                    LiliTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = "Identifiant (si fourni)",
                        placeholder = "Identifiant fourni par le fournisseur"
                    )
                    LiliTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = "Mot de passe (si fourni)",
                        placeholder = "Mot de passe fourni par le fournisseur",
                        isPassword = true
                    )
                }

                LiliTextField(
                    value = expirationDate,
                    onValueChange = { expirationDate = it },
                    label = "Date d'expiration (optionnelle)",
                    placeholder = "AAAA-MM-JJ ou laisser vide"
                )

                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        color = palette.liveBadge,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Button(
                    onClick = {
                        val rawUrl = serverUrl.trim()
                        val parsedUrlDraft = QrCodeUtils.parseSubscriptionPayload(rawUrl)
                        val normalizedUrl = rawUrl.lowercase()
                        // Users often paste a complete provider link directly into the
                        // server field. Recognize M3U/M3U8 and Xtream get.php URLs even
                        // when the selector is still on its default Xtream option.
                        val detectedDraft = when {
                            normalizedUrl.contains("get.php") &&
                                parsedUrlDraft != null &&
                                parsedUrlDraft.resolvedType() == SubscriptionType.XTREAM &&
                                parsedUrlDraft.username.isNotBlank() &&
                                parsedUrlDraft.password.isNotBlank() -> parsedUrlDraft
                            normalizedUrl.substringBefore('?').endsWith(".m3u8") &&
                                parsedUrlDraft != null &&
                                parsedUrlDraft.resolvedType() == SubscriptionType.M3U8 -> parsedUrlDraft
                            normalizedUrl.substringBefore('?').endsWith(".m3u") &&
                                parsedUrlDraft != null &&
                                parsedUrlDraft.resolvedType() == SubscriptionType.M3U -> parsedUrlDraft
                            else -> null
                        }
                        val effectiveType = detectedDraft?.resolvedType() ?: selectedType
                        val effectiveUser = detectedDraft?.username?.takeIf { it.isNotBlank() } ?: username
                        val effectivePassword = detectedDraft?.password?.takeIf { it.isNotBlank() } ?: password
                        val effectiveUrl = detectedDraft?.serverUrl?.takeIf { it.isNotBlank() } ?: rawUrl
                        when {
                            rawUrl.isBlank() -> errorText = "Veuillez saisir l'URL du serveur ou de la playlist."
                            effectiveType == SubscriptionType.XTREAM &&
                                (effectiveUser.isBlank() || effectivePassword.isBlank()) ->
                                errorText = "Nom d'utilisateur et mot de passe requis pour Xtream Codes."
                            effectiveType == SubscriptionType.STALKER && macAddress.filter { it.isLetterOrDigit() }.length < 12 ->
                                errorText = "Adresse MAC Stalker invalide."
                            else -> {
                                onSubmit(
                                    SubscriptionDraft(
                                        name = name.ifBlank { detectedDraft?.name ?: effectiveType.labelFr },
                                        type = effectiveType.name,
                                        serverUrl = effectiveUrl,
                                        username = effectiveUser,
                                        password = effectivePassword,
                                        macAddress = macAddress,
                                        expirationDate = expirationDate
                                    )
                                )
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.background
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("submit_subscription_button")
                ) {
                    Text("Connecter et synchroniser", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun QrOnboardingDialog(
    onDismiss: () -> Unit,
    onSubscriptionReceived: (SubscriptionDraft) -> Unit
) {
    val palette = LiliTheme.colors
    val scope = rememberCoroutineScope()
    var portalUrl by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val server = LocalQrOnboardingServer(
            scope = scope,
            onSubscriptionReceived = { draft ->
                onSubscriptionReceived(draft)
            }
        )
        portalUrl = server.start()
        onDispose { server.stop() }
    }

    val qrBitmap = remember(portalUrl) {
        portalUrl?.let { QrCodeUtils.generateQrBitmap(it, 520) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(
                1.1.dp,
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(palette.primary.copy(alpha = 0.72f), palette.secondaryLight.copy(alpha = 0.45f), palette.textSecondary.copy(alpha = 0.30f))
                )
            ),
            modifier = Modifier
                .padding(18.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = palette.primary)
                        Text(
                            text = "Ajout via Téléphone",
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.primary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = palette.textPrimary)
                    }
                }

                Text(
                    text = "Scannez ce QR Code avec l'appareil photo de votre téléphone (sur le même Wi-Fi) pour envoyer un abonnement Xtream, M3U ou Stalker.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )

                Surface(
                    color = palette.primary.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.8.dp, palette.primary.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "Accès sécurisé : l'interface mobile permet uniquement d'ajouter un abonnement IPTV sans accès aux paramètres ni au code PIN de la TV.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primarySoft,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }

                if (qrBitmap != null) {
                    Surface(
                        color = palette.textPrimary,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(2.dp, palette.primary)
                    ) {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "QR Code d'ajout d'abonnement LILI STUDIO",
                            modifier = Modifier
                                .padding(12.dp)
                                .size(220.dp)
                        )
                    }
                }

                if (portalUrl.isNullOrBlank() || qrBitmap == null) {
                    Text(
                        text = if (portalUrl.isNullOrBlank())
                            "Connectez le téléviseur au Wi-Fi ou à Ethernet, puis rouvrez cet écran pour créer un QR Code accessible au téléphone."
                        else
                            "Impossible de générer le QR Code. Fermez puis rouvrez cet écran.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.liveBadge,
                        textAlign = TextAlign.Center
                    )
                }

                if (!portalUrl.isNullOrBlank()) {
                    Surface(
                        color = palette.background,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle)
                    ) {
                        Text(
                            text = portalUrl.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ShareSubscriptionQrDialog(
    subscription: SubscriptionEntity,
    onDismiss: () -> Unit
) {
    val palette = LiliTheme.colors
    var sharePassphrase by remember { mutableStateOf("") }
    var showQr by remember { mutableStateOf(false) }
    val payload = remember(subscription, showQr, sharePassphrase) {
        if (showQr && sharePassphrase.length >= QrCodeUtils.MIN_SHARE_PASSPHRASE_LENGTH) {
            QrCodeUtils.encodeEncryptedSubscriptionPayload(subscription, sharePassphrase).getOrNull()
        } else null
    }
    val qrBitmap = remember(payload) { payload?.let { QrCodeUtils.generateQrBitmap(it, 520) } }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(
                1.1.dp,
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(palette.primary.copy(alpha = 0.72f), palette.secondaryLight.copy(alpha = 0.45f))
                )
            )
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Partager « ${subscription.name} »",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.primary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Le QR LILI STUDIO est chiffré (AES-256-GCM) : les identifiants et le lien du serveur n'apparaissent jamais en clair. Communiquez le mot de passe séparément du QR.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )
                LiliTextField(
                    value = sharePassphrase,
                    onValueChange = {
                        sharePassphrase = it
                        showQr = false
                    },
                    label = "Mot de passe temporaire du QR (min. ${QrCodeUtils.MIN_SHARE_PASSPHRASE_LENGTH} caractères)",
                    placeholder = "Mot de passe temporaire"
                )
                Button(
                    onClick = { showQr = true },
                    enabled = sharePassphrase.length >= QrCodeUtils.MIN_SHARE_PASSPHRASE_LENGTH,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.background
                    )
                ) {
                    Text("Générer le QR chiffré", fontWeight = FontWeight.Bold)
                }
                if (qrBitmap != null) {
                    Surface(
                        color = palette.textPrimary,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.dp, palette.primary)
                    ) {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "QR Code de partage chiffré",
                            modifier = Modifier
                                .padding(10.dp)
                                .size(210.dp)
                        )
                    }
                    Text(
                        text = "À scanner depuis LILI STUDIO puis saisir le même mot de passe. Générez un nouveau QR après chaque partage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.background
                    )
                ) {
                    Text("Fermer", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun QrScannerDialog(
    onDismiss: () -> Unit,
    onSubscriptionScanned: (SubscriptionDraft) -> Unit
) {
    val palette = LiliTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var scanError by remember { mutableStateOf<String?>(null) }
    var manualText by remember { mutableStateOf("") }
    val handled = remember { AtomicBoolean(false) }
    var boundCameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var pendingEncrypted by remember { mutableStateOf<String?>(null) }
    var sharePassphrase by remember { mutableStateOf("") }
    var sharePassphraseError by remember { mutableStateOf<String?>(null) }

    fun consumeScannedText(raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) return
        if (QrCodeUtils.isEncryptedSharePayload(text)) {
            pendingEncrypted = text
            sharePassphrase = ""
            sharePassphraseError = null
            scanError = null
            runCatching { boundCameraProvider?.unbindAll() }
            return
        }
        val draft = QrCodeUtils.parseSubscriptionPayload(text)
        if (draft != null) {
            if (handled.compareAndSet(false, true)) {
                onSubscriptionScanned(draft)
            }
        } else {
            scanError = "Format non reconnu. Collez une URL M3U/M3U8, un JSON ou un lien LILI STUDIO."
        }
    }

    DisposableEffect(boundCameraProvider) {
        onDispose {
            runCatching { boundCameraProvider?.unbindAll() }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bitmap = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
                        decoder.isMutableRequired = true
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
            }.getOrNull()

            val decoded = bitmap?.let { QrCodeUtils.decodeQrFromBitmap(it) }
            if (decoded != null) {
                consumeScannedText(decoded)
            } else {
                scanError = "Aucun QR Code IPTV valide détecté dans cette image."
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier
                .padding(18.dp)
                .widthIn(max = 540.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = palette.primary)
                        Text(
                            text = "Importer un QR Code",
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.primary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = palette.textPrimary)
                    }
                }

                if (hasCameraPermission) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.background)
                    ) {
                        val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
                        DisposableEffect(Unit) {
                            onDispose { analysisExecutor.shutdown() }
                        }
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    val cameraProvider = cameraProviderFuture.get()
                                    boundCameraProvider = cameraProvider
                                    val preview = Preview.Builder().build().apply {
                                        surfaceProvider = previewView.surfaceProvider
                                    }
                                    val analysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                    analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                        try {
                                            if (!handled.get()) {
                                                val plane = imageProxy.planes.firstOrNull()
                                                if (plane != null) {
                                                    // CameraX Y planes are often padded. Copy using row/pixel
                                                    // strides into the tightly packed buffer ZXing expects.
                                                    val width = imageProxy.width
                                                    val height = imageProxy.height
                                                    val source = plane.buffer.duplicate()
                                                    val bytes = ByteArray(width * height)
                                                    var target = 0
                                                    for (row in 0 until height) {
                                                        val rowStart = row * plane.rowStride
                                                        for (column in 0 until width) {
                                                            bytes[target++] = source.get(rowStart + column * plane.pixelStride)
                                                        }
                                                    }
                                                    val text = QrCodeUtils.decodeQrFromYuv(bytes, width, height)
                                                    if (text != null && QrCodeUtils.isEncryptedSharePayload(text)) {
                                                        if (handled.compareAndSet(false, true)) {
                                                            previewView.post {
                                                                pendingEncrypted = text
                                                                sharePassphrase = ""
                                                                sharePassphraseError = null
                                                                scanError = null
                                                                runCatching { boundCameraProvider?.unbindAll() }
                                                            }
                                                        }
                                                    } else {
                                                        val draft = text?.let { QrCodeUtils.parseSubscriptionPayload(it) }
                                                        if (draft != null && handled.compareAndSet(false, true)) {
                                                            previewView.post { onSubscriptionScanned(draft) }
                                                        }
                                                    }
                                                }
                                            }
                                        } catch (_: Exception) {
                                            // Ignore unreadable camera frames and keep scanning.
                                        } finally {
                                            imageProxy.close()
                                        }
                                    }
                                    runCatching {
                                        cameraProvider.unbindAll()
                                        cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            analysis
                                        )
                                    }.onFailure { error ->
                                        previewView.post {
                                            scanError = "Impossible d'ouvrir la caméra : ${error.message ?: "erreur inconnue"}"
                                        }
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.background
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Caméra")
                        }
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = palette.primary)
                            Spacer(Modifier.width(6.dp))
                            Text("Galerie")
                        }
                    }
                }

                if (hasCameraPermission) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = palette.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("Importer une image QR depuis la galerie")
                    }
                }

                LiliTextField(
                    value = manualText,
                    onValueChange = { manualText = it },
                    label = "Ou coller un lien / code lilistudio://",
                    placeholder = "https://...m3u8 ou lilistudio://subscribe?..."
                )

                if (scanError != null) {
                    Text(scanError.orEmpty(), color = palette.liveBadge, style = MaterialTheme.typography.bodyMedium)
                }

                Button(
                    onClick = {
                        consumeScannedText(manualText)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.background
                    ),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Importer", fontWeight = FontWeight.Bold)
                }

                pendingEncrypted?.let {
                    Text(
                        text = "QR LILI STUDIO chiffré détecté. Saisissez le mot de passe communiqué séparément pour déchiffrer l'abonnement.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    LiliTextField(
                        value = sharePassphrase,
                        onValueChange = {
                            sharePassphrase = it
                            sharePassphraseError = null
                        },
                        label = "Mot de passe du QR chiffré",
                        placeholder = "Mot de passe",
                        isPassword = true
                    )
                    if (sharePassphraseError != null) {
                        Text(
                            sharePassphraseError.orEmpty(),
                            color = palette.liveBadge,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Button(
                        onClick = {
                            val draft = QrCodeUtils.decodeEncryptedSubscriptionPayload(pendingEncrypted.orEmpty(), sharePassphrase)
                            if (draft != null) {
                                pendingEncrypted = null
                                sharePassphrase = ""
                                onSubscriptionScanned(draft)
                            } else {
                                sharePassphraseError = "Mot de passe incorrect ou QR endommagé. Vérifiez le code et réessayez."
                            }
                        },
                        enabled = sharePassphrase.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.background
                        ),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Déchiffrer l'abonnement", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiliTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    isPassword: Boolean = false
) {
    val palette = LiliTheme.colors
    val context = LocalContext.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        trailingIcon = {
            androidx.compose.material3.TextButton(
                onClick = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    val pasted = clipboard?.primaryClip
                        ?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(0)
                        ?.coerceToText(context)
                        ?.toString()
                    if (!pasted.isNullOrEmpty()) onValueChange(pasted)
                }
            ) {
                Text("Coller", color = palette.primary)
            }
        },
        label = { Text(label, color = palette.textSecondary) },
        placeholder = { Text(placeholder, color = palette.textSecondary.copy(alpha = 0.5f)) },
        singleLine = true,
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.primary,
            unfocusedBorderColor = palette.borderSubtle,
            focusedContainerColor = palette.surfaceGlass,
            unfocusedContainerColor = palette.surfaceGlass,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun UpdateAvailableDialog(
    updateInfo: com.example.data.update.AppUpdateInfo,
    downloadProgress: Int?,
    onDismiss: () -> Unit,
    onInstallNow: () -> Unit
) {
    val palette = LiliTheme.colors
    Dialog(onDismissRequest = { if (downloadProgress == null) onDismiss() }) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(
                1.2.dp,
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(palette.primary, palette.secondaryLight.copy(alpha = 0.65f))
                )
            ),
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Nouvelle mise à jour LILI STUDIO",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.primary
                )
                Text(
                    text = "Version ${updateInfo.versionName} disponible",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primarySoft,
                    fontWeight = FontWeight.Bold
                )
                if (updateInfo.releaseNotes.isNotBlank()) {
                    Text(
                        text = updateInfo.releaseNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
                if (downloadProgress != null) {
                    Text(
                        text = "Téléchargement en cours : $downloadProgress%",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.primary
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Plus tard", color = palette.textPrimary)
                        }
                        Button(
                            onClick = onInstallNow,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.background
                            ),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Mettre à jour", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
