package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.LiliAiUiState
import com.example.ui.components.liliFocusableCard
import com.example.ui.theme.LiliTheme

private val LiliAiPresetQuestions = listOf(
    "Film recommandé pour ce soir",
    "Diagnostic chargement VOD",
    "Aide transfert QR",
    "Idées séries famille"
)

@Composable
fun AiConciergeDialog(
    aiState: LiliAiUiState,
    onAsk: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LiliTheme.colors
    var prompt by remember { mutableStateOf("") }
    val busy = aiState is LiliAiUiState.Loading || aiState is LiliAiUiState.Streaming

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(
                width = 1.4.dp,
                brush = Brush.linearGradient(listOf(palette.primary, palette.primaryMuted, palette.primarySoft))
            ),
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 700.dp)
                .fillMaxWidth()
                .testTag("ai_concierge_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(palette.primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "IA",
                                tint = palette.background,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "LILI8K IA",
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Aide catalogue & diagnostic",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (aiState !is LiliAiUiState.Idle) {
                            IconButton(
                                onClick = onClear,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = "Effacer", tint = palette.textSecondary)
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(48.dp).testTag("ai_dialog_close")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = palette.primary)
                        }
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(LiliAiPresetQuestions) { item ->
                        Surface(
                            color = palette.surfaceGlassElevated,
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.4f)),
                            modifier = Modifier.liliFocusableCard(
                                shape = RoundedCornerShape(99.dp),
                                focusedScale = 1.03f,
                                onClick = { if (!busy) onAsk(item) }
                            )
                        ) {
                            Text(
                                text = item,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primarySoft,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                Surface(
                    color = palette.background.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 320.dp)
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            when (aiState) {
                                LiliAiUiState.Idle -> Text(
                                    text = "Posez une question en français ou en arabe.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary
                                )
                                LiliAiUiState.Loading -> Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = palette.primary,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text("Chargement...", color = palette.primarySoft)
                                }
                                is LiliAiUiState.Streaming -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(aiState.text, color = palette.textPrimary, style = MaterialTheme.typography.bodyLarge)
                                    CircularProgressIndicator(
                                        color = palette.primary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                is LiliAiUiState.Success -> Text(
                                    text = aiState.text,
                                    color = palette.textPrimary,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                is LiliAiUiState.Error -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = palette.liveBadge)
                                    Text(aiState.message, color = palette.liveBadge, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        placeholder = { Text("Votre question...", color = palette.textSecondary) },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primary,
                            unfocusedBorderColor = palette.borderSubtle,
                            focusedContainerColor = palette.surfaceGlass,
                            unfocusedContainerColor = palette.surfaceGlass,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier.weight(1f).testTag("ai_prompt_input")
                    )

                    Button(
                        onClick = {
                            val clean = prompt.trim()
                            if (clean.isNotEmpty() && !busy) {
                                prompt = ""
                                onAsk(clean)
                            }
                        },
                        enabled = prompt.isNotBlank() && !busy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.background
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(52.dp).testTag("ai_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Envoyer")
                        Spacer(Modifier.width(6.dp))
                        Text("Envoyer", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
