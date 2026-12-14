package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.components.liliFocusableCard
import com.example.ui.theme.LiliTheme

@Composable
fun ParentalPinPromptDialog(
    onVerifyPin: (String) -> Boolean,
    onDismiss: () -> Unit
) {
    val palette = LiliTheme.colors
    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier.widthIn(max = 360.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = palette.primary, modifier = Modifier.size(34.dp))
                Text(
                    text = "Contrôle Parental",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = "Saisissez votre code PIN à 4 chiffres",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )

                PinDotsRow(length = pin.length)

                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), color = palette.liveBadge, style = MaterialTheme.typography.bodyMedium)
                }

                PinNumericPad(
                    onDigit = { digit ->
                        errorMsg = null
                        if (pin.length < 4) {
                            val next = pin + digit
                            pin = next
                            if (next.length == 4) {
                                if (!onVerifyPin(next)) {
                                    errorMsg = "Code PIN incorrect"
                                    pin = ""
                                }
                            }
                        }
                    },
                    onBackspace = {
                        if (pin.isNotEmpty()) pin = pin.dropLast(1)
                    }
                )

                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textSecondary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Annuler")
                }
            }
        }
    }
}

@Composable
fun ParentalPinSetupDialog(
    onSavePin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LiliTheme.colors
    var stepConfirm by remember { mutableStateOf(false) }
    var firstPin by remember { mutableStateOf("") }
    var currentPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier.widthIn(max = 360.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = palette.primary, modifier = Modifier.size(34.dp))
                Text(
                    text = if (!stepConfirm) "Nouveau code PIN" else "Confirmer le code PIN",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = if (!stepConfirm) "Choisissez un code PIN à 4 chiffres" else "Saisissez à nouveau le code PIN",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )

                PinDotsRow(length = currentPin.length)

                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), color = palette.liveBadge, style = MaterialTheme.typography.bodyMedium)
                }

                PinNumericPad(
                    onDigit = { digit ->
                        errorMsg = null
                        if (currentPin.length < 4) {
                            val next = currentPin + digit
                            currentPin = next
                            if (next.length == 4) {
                                if (!stepConfirm) {
                                    firstPin = next
                                    currentPin = ""
                                    stepConfirm = true
                                } else {
                                    if (next == firstPin) {
                                        onSavePin(next)
                                    } else {
                                        errorMsg = "Les codes ne correspondent pas"
                                        firstPin = ""
                                        currentPin = ""
                                        stepConfirm = false
                                    }
                                }
                            }
                        }
                    },
                    onBackspace = {
                        if (currentPin.isNotEmpty()) currentPin = currentPin.dropLast(1)
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textSecondary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Annuler")
                    }
                    if (currentPin.length == 4) {
                        Button(
                            onClick = { onSavePin(currentPin) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.background
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Valider", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinDotsRow(length: Int) {
    val palette = LiliTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(4) { idx ->
            val filled = idx < length
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .background(
                        color = if (filled) palette.primary else palette.background,
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
private fun PinNumericPad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit
) {
    val palette = LiliTheme.colors
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("", "0", "DEL")
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { key ->
                    when (key) {
                        "" -> Box(modifier = Modifier.size(64.dp))
                        "DEL" -> {
                            Surface(
                                color = palette.background,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(64.dp)
                                    .liliFocusableCard(shape = CircleShape, onClick = onBackspace)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                        contentDescription = "Effacer",
                                        tint = palette.primary
                                    )
                                }
                            }
                        }
                        else -> {
                            Surface(
                                color = palette.background,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(64.dp)
                                    .liliFocusableCard(
                                        shape = CircleShape,
                                        onClick = { onDigit(key) }
                                    )
                                    .testTag("pin_key_$key")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = key,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.SemiBold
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
