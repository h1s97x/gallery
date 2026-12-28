package com.zenkit.gallery.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.TimelineDay
import com.zenkit.gallery.ui.components.EmptyState
import com.zenkit.gallery.ui.components.GalleryIcons
import com.zenkit.gallery.ui.components.LoadingBlock
import com.zenkit.gallery.ui.components.MediaGrid
import com.zenkit.gallery.ui.components.RoundIconButton
import com.zenkit.gallery.ui.theme.LocalGalleryPalette

@Composable
fun AlbumDetailScreen(
    state: GalleryUiState,
    route: AlbumRoute,
    gridState: LazyGridState,
    onBack: () -> Unit,
    onLoadMore: () -> Unit,
    onOpen: (MediaItem) -> Unit,
    onLongPress: (MediaItem) -> Unit,
    onToggleSelect: (MediaItem) -> Unit,
    onClearSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onDeleteSelected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    BackHandler {
        if (state.selection.active) onClearSelection() else onBack()
    }
    val album = remember(state.albums, route.bucketId) { state.albums.firstOrNull { it.bucketId == route.bucketId } }
    val items = state.albumItems.items
    val allSelected = items.isNotEmpty() && state.selection.selected.containsAll(items.map { it.id })
    val subtitle = when {
        !state.albumItems.loaded && state.albumLoading -> "正在读取…"
        album != null -> "${album.itemCount} 项"
        else -> "${items.size} 项"
    }

    Column(modifier = modifier.fillMaxSize().background(palette.background)) {
        if (state.selection.active) {
            SelectionTopBar(
                count = state.selection.count,
                allSelected = allSelected,
                onClose = onClearSelection,
                onSelectAll = onSelectAll,
                onDelete = onDeleteSelected,
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 16.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIconButton(
                    icon = GalleryIcons.Back,
                    contentDescription = "返回",
                    onClick = onBack,
                )
                Column(modifier = Modifier.weight(1f).padding(start = 6.dp)) {
                    Text(
                        text = route.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            when {
                !state.albumItems.loaded && state.albumLoading -> LoadingBlock("正在读取相册…")
                state.albumItems.loaded && items.isEmpty() -> EmptyState(
                    icon = GalleryIcons.AlbumsTab,
                    title = "这个相册是空的",
                    description = "相册里的照片或视频被移走后，会显示在这里",
                    modifier = Modifier.padding(bottom = 60.dp),
                )
                else -> {
                    val days = remember(items) { listOf(TimelineDay(epochDay = 0L, title = "", items = items)) }
                    MediaGrid(
                        days = days,
                        showHeaders = false,
                        columns = state.columns.columns,
                        favorites = state.favorites,
                        selection = state.selection,
                        hasMore = state.albumItems.hasMore,
                        loading = state.albumLoading,
                        gridState = gridState,
                        onLoadMore = onLoadMore,
                        onClick = { item ->
                            if (state.selection.active) onToggleSelect(item) else onOpen(item)
                        },
                        onLongClick = { item ->
                            if (state.selection.active) onToggleSelect(item) else onLongPress(item)
                        },
                    )
                }
            }
        }
    }
}
