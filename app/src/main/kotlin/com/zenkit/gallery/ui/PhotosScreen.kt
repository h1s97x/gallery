package com.zenkit.gallery.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zenkit.gallery.domain.GridColumns
import com.zenkit.gallery.domain.MediaFilter
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.TimelineGrouper
import com.zenkit.gallery.ui.components.EmptyState
import com.zenkit.gallery.ui.components.FilterPill
import com.zenkit.gallery.ui.components.GalleryIcons
import com.zenkit.gallery.ui.components.LoadingBlock
import com.zenkit.gallery.ui.components.MediaGrid
import com.zenkit.gallery.ui.components.RoundIconButton
import com.zenkit.gallery.ui.theme.LocalGalleryPalette

@Composable
fun PhotosScreen(
    state: GalleryUiState,
    gridState: LazyGridState,
    onFilter: (MediaFilter) -> Unit,
    onRefresh: () -> Unit,
    onColumns: (GridColumns) -> Unit,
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
    val selectable = state.photos.items
    val allSelected = selectable.isNotEmpty() && state.selection.selected.containsAll(selectable.map { it.id })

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
            PhotosHeader(
                state = state,
                onFilter = onFilter,
                onRefresh = onRefresh,
                onColumns = onColumns,
            )
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val items = state.photos.items
            when {
                !state.photos.loaded && state.photosLoading -> LoadingBlock("正在读取相册…")
                state.photos.loaded && items.isEmpty() -> EmptyPhotos(filter = state.filter)
                else -> {
                    val days = remember(items) { TimelineGrouper.group(items) }
                    MediaGrid(
                        days = days,
                        showHeaders = true,
                        columns = state.columns.columns,
                        favorites = state.favorites,
                        selection = state.selection,
                        hasMore = state.photos.hasMore,
                        loading = state.photosLoading,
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

@Composable
private fun PhotosHeader(
    state: GalleryUiState,
    onFilter: (MediaFilter) -> Unit,
    onRefresh: () -> Unit,
    onColumns: (GridColumns) -> Unit,
) {
    val palette = LocalGalleryPalette.current
    var menuOpen by remember { mutableStateOf(false) }
    val subtitle = when {
        state.photosLoading && !state.photos.loaded -> "正在读取…"
        state.filter == MediaFilter.FAVORITES -> "收藏 ${state.favorites.size} 项"
        state.totalCount >= 0 -> "共 ${state.totalCount} 项"
        else -> "本地照片与视频"
    }
    Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "照片",
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.text,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
            RoundIconButton(
                icon = GalleryIcons.Refresh,
                contentDescription = "刷新",
                onClick = onRefresh,
            )
            Box {
                RoundIconButton(
                    icon = GalleryIcons.Grid,
                    contentDescription = "网格密度",
                    onClick = { menuOpen = true },
                )
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = palette.surface,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    GridColumns.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${option.columns} 列",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.text,
                                    )
                                    if (option == state.columns) {
                                        Spacer(Modifier.width(8.dp))
                                        Icon(
                                            imageVector = GalleryIcons.Check,
                                            contentDescription = "当前",
                                            modifier = Modifier.size(16.dp),
                                            tint = palette.accent,
                                        )
                                    }
                                }
                            },
                            onClick = {
                                menuOpen = false
                                onColumns(option)
                            },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MediaFilter.entries.forEach { filter ->
                FilterPill(
                    text = filterLabel(filter),
                    selected = state.filter == filter,
                    onClick = { onFilter(filter) },
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** 多选模式顶栏：关闭 / 已选 N 项 / 全选 / 删除。 */
@Composable
fun SelectionTopBar(
    count: Int,
    allSelected: Boolean,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(
            icon = GalleryIcons.Close,
            contentDescription = "退出多选",
            onClick = onClose,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "已选 $count 项",
            style = MaterialTheme.typography.titleMedium,
            color = palette.text,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onSelectAll) {
            Text(
                text = if (allSelected) "取消全选" else "全选",
                style = MaterialTheme.typography.labelLarge,
                color = palette.onAccentSoft,
            )
        }
        RoundIconButton(
            icon = GalleryIcons.Trash,
            contentDescription = "删除所选",
            onClick = onDelete,
            tint = palette.danger,
        )
    }
}

@Composable
private fun EmptyPhotos(filter: MediaFilter) {
    when (filter) {
        MediaFilter.ALL -> EmptyState(
            icon = GalleryIcons.PhotosTab,
            title = "暂无照片或视频",
            description = "相机拍照、截屏或保存图片后，会显示在这里",
            modifier = Modifier.padding(bottom = 60.dp),
        )
        MediaFilter.IMAGES -> EmptyState(
            icon = GalleryIcons.PhotosTab,
            title = "暂无图片",
            description = "本机还没有图片文件",
            modifier = Modifier.padding(bottom = 60.dp),
        )
        MediaFilter.VIDEOS -> EmptyState(
            icon = GalleryIcons.Play,
            title = "暂无视频",
            description = "本机还没有视频文件",
            modifier = Modifier.padding(bottom = 60.dp),
        )
        MediaFilter.FAVORITES -> EmptyState(
            icon = GalleryIcons.Heart,
            title = "暂无收藏",
            description = "在全屏查看时点击右上角爱心，即可收藏到这里",
            modifier = Modifier.padding(bottom = 60.dp),
        )
    }
}

fun filterLabel(filter: MediaFilter): String = when (filter) {
    MediaFilter.ALL -> "全部"
    MediaFilter.IMAGES -> "图片"
    MediaFilter.VIDEOS -> "视频"
    MediaFilter.FAVORITES -> "收藏"
}
