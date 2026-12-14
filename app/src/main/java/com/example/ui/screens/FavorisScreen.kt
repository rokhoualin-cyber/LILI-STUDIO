package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FavoriteEntity
import com.example.ui.components.CategoryFilterStrip
import com.example.ui.components.liliFocusableCard
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType

@Composable
fun FavorisScreen(
    favorites: List<FavoriteEntity>,
    onPlayFavorite: (FavoriteEntity) -> Unit,
    onRemoveFavorite: (String) -> Unit,
    isWideLayout: Boolean
) {
    val palette = LiliTheme.colors
    val deviceType = LocalLiliDeviceType.current
    val isTv = deviceType == LiliDeviceType.ANDROID_TV
    val filters = listOf("Tous", "Chaînes", "Films", "Séries")
    var selectedFilter by remember { mutableStateOf("Tous") }

    val filtered = remember(favorites, selectedFilter) {
        when (selectedFilter) {
            "Chaînes" -> favorites.filter { it.itemType == "CHANNEL" }
            "Films" -> favorites.filter { it.itemType == "MOVIE" }
            "Séries" -> favorites.filter { it.itemType == "SERIES" }
            else -> favorites
        }
    }

    val horizontalPad = when {
        isTv -> 40.dp
        isWideLayout -> 28.dp
        else -> 16.dp
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizontalPad, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Favoris",
                style = MaterialTheme.typography.displayMedium,
                color = palette.textPrimary
            )
            Text(
                text = "Votre sélection personnelle de chaînes, films et séries.",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textSecondary
            )
        }

        if (favorites.isNotEmpty()) {
            CategoryFilterStrip(
                categories = filters,
                selectedCategory = selectedFilter,
                onSelectCategory = { selectedFilter = it }
            )

            if (isWideLayout) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 320.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.itemKey }) { fav ->
                        FavoriteCard(
                            fav = fav,
                            onPlay = { onPlayFavorite(fav) },
                            onRemove = { onRemoveFavorite(fav.itemKey) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.itemKey }) { fav ->
                        FavoriteCard(
                            fav = fav,
                            onPlay = { onPlayFavorite(fav) },
                            onRemove = { onRemoveFavorite(fav.itemKey) }
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = palette.surfaceGlass,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.widthIn(max = 480.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(52.dp)
                        )
                        Text(
                            text = "Aucun favori enregistré",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Appuyez sur le cœur d'une chaîne ou d'un film pour le retrouver ici instantanément.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteCard(
    fav: FavoriteEntity,
    onPlay: () -> Unit,
    onRemove: () -> Unit
) {
    val palette = LiliTheme.colors
    Surface(
        color = palette.surfaceGlass,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .liliFocusableCard(
                shape = RoundedCornerShape(16.dp),
                focusedScale = 1.02f,
                onClick = onPlay
            )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = palette.primary,
                shape = CircleShape,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Lire", tint = palette.background)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = fav.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = fav.subtitle.ifBlank { fav.itemType },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Retirer des favoris",
                    tint = palette.textSecondary
                )
            }
        }
    }
}
