package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType

/**
 * Refined editorial section header used across all 19 LILI8K sections.
 * Pairs a champagne-gold accent bar & icon halo with crisp ivory title and subtle silver subtitle.
 */
@Composable
fun LiliSectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String = "",
    countBadge: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    val palette = LiliTheme.colors
    val isTv = LocalLiliDeviceType.current == LiliDeviceType.ANDROID_TV

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isTv) 16.dp else 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(if (isTv) 46.dp else 38.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(palette.primarySoft, palette.primary, palette.secondary, palette.secondary.copy(alpha = 0.15f))
                        ),
                        shape = RoundedCornerShape(4.dp)
                    )
            )
            Surface(
                color = palette.secondary.copy(alpha = 0.18f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    0.95.dp,
                    Brush.linearGradient(
                        listOf(palette.primary.copy(alpha = 0.55f), palette.secondaryLight.copy(alpha = 0.42f))
                    )
                ),
                modifier = Modifier.size(if (isTv) 48.dp else 42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = palette.primarySoft,
                        modifier = Modifier.size(if (isTv) 24.dp else 21.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = title,
                        style = if (isTv) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!countBadge.isNullOrBlank()) {
                        Surface(
                            color = palette.secondary.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.75.dp, palette.secondaryLight.copy(alpha = 0.40f))
                        ) {
                            Text(
                                text = countBadge,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primarySoft,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

/**
 * Selective frosted graphite-navy glass container with subtle silver/champagne hairline.
 */
@Composable
fun LiliGlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    elevated: Boolean = false,
    borderColor: Color? = null,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LiliTheme.colors
    Surface(
        color = if (elevated) palette.surfaceGlassElevated else palette.surfaceGlass,
        shape = shape,
        border = BorderStroke(
            0.8.dp,
            borderColor ?: palette.textSecondary.copy(alpha = 0.18f)
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

/**
 * Refined empty state avoiding generic heavy cards.
 */
@Composable
fun LiliEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val palette = LiliTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = palette.primary.copy(alpha = 0.10f),
            shape = CircleShape,
            border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.28f)),
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.textPrimary,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            textAlign = TextAlign.Center
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.background
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(actionLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * TV-safe search input:
 * - On Phone/Tablet: behaves as a sleek immediate OutlinedTextField.
 * - On Android TV: displays a D-pad focusable search pill first so navigating past it with the
 *   remote NEVER pops up the on-screen keyboard automatically. Pressing OK activates editing.
 */
@Composable
fun LiliSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String = "lili_search_field"
) {
    val palette = LiliTheme.colors
    val isTv = LocalLiliDeviceType.current == LiliDeviceType.ANDROID_TV
    var isEditingOnTv by remember { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val inputFocusRequester = remember { FocusRequester() }

    if (isTv && !isEditingOnTv) {
        Surface(
            color = palette.surfaceGlass,
            shape = RoundedCornerShape(14.dp),
            modifier = modifier
                .fillMaxWidth()
                .height(52.dp)
                .liliFocusableCard(
                    shape = RoundedCornerShape(14.dp),
                    focusedScale = 1.015f,
                    unfocusedBorderColor = palette.textSecondary.copy(alpha = 0.24f),
                    onClick = { isEditingOnTv = true }
                )
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Rechercher",
                    tint = palette.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = query.ifBlank { placeholder },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (query.isBlank()) palette.textSecondary else palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Effacer",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    Text(
                        text = "OK",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary.copy(alpha = 0.72f)
                    )
                }
            }
        }
    } else {
        LaunchedEffect(isEditingOnTv) {
            if (isTv && isEditingOnTv) {
                runCatching { inputFocusRequester.requestFocus() }
                keyboardController?.show()
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    text = placeholder,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.primary)
            },
            trailingIcon = {
                if (query.isNotEmpty() || (isTv && isEditingOnTv)) {
                    IconButton(
                        onClick = {
                            if (query.isNotEmpty()) {
                                onQueryChange("")
                            } else {
                                isEditingOnTv = false
                                keyboardController?.hide()
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = if (query.isNotEmpty()) "Effacer" else "Fermer",
                            tint = palette.textSecondary
                        )
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    keyboardController?.hide()
                    if (isTv) isEditingOnTv = false
                }
            ),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = palette.surfaceGlassElevated,
                unfocusedContainerColor = palette.surfaceGlass,
                focusedBorderColor = palette.primary,
                unfocusedBorderColor = palette.textSecondary.copy(alpha = 0.24f),
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                cursorColor = palette.primary
            ),
            modifier = modifier
                .fillMaxWidth()
                .focusRequester(inputFocusRequester)
                .testTag(testTag)
        )
    }
}
