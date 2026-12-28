package com.zenkit.gallery.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.SelectionState
import com.zenkit.gallery.domain.TimelineDay
import com.zenkit.gallery.ui.theme.LocalGalleryPalette

/** 单个媒体缩略图格子（正方形裁切 + 视频时长角标 + 收藏角标 + 多选圈）。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaTile(
    item: MediaItem,
    favorite: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    val loader = LocalImageLoader.current
    val thumb by produceState<ImageBitmap?>(
        initialValue = loader.peekThumb(item.id, item.isVideo)?.asImageBitmap(),
        item.id,
        item.isVideo,
    ) {
        value = loader.loadThumb(item.id, item.isVideo)?.asImageBitmap()
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.thumbPlaceholder)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics {
                contentDescription = if (item.isVideo) "视频 ${item.displayName}" else "图片 ${item.displayName}"
            },
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb!!,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (item.isVideo) GalleryIcons.Play else GalleryIcons.PhotosTab,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                    tint = palette.muted.copy(alpha = 0.45f),
                )
            }
        }
        if (favorite && !selectionMode) {
            FavoriteMark(Modifier.align(Alignment.TopStart).padding(5.dp))
        }
        if (item.isVideo) {
            VideoBadge(
                durationMs = item.durationMs,
                modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp),
            )
        }
        if (selectionMode) {
            SelectionMark(
                selected = selected,
                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp),
            )
        }
    }
}

/**
 * 媒体网格：支持带日期分组头的时间线（showHeaders = true）与平铺网格（相册详情）。
 * 滚动到接近底部时通过 onLoadMore 触发分页加载。
 */
@Composable
fun MediaGrid(
    days: List<TimelineDay>,
    showHeaders: Boolean,
    columns: Int,
    favorites: Set<Long>,
    selection: SelectionState,
    hasMore: Boolean,
    loading: Boolean,
    gridState: LazyGridState,
    onLoadMore: () -> Unit,
    onClick: (MediaItem) -> Unit,
    onLongClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    val totalItems = remember(days) { days.sumOf { it.items.size } }

    val endReached by remember {
        derivedStateOf {
            val info = gridState.layoutInfo
            val count = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            count > 0 && lastVisible >= count - 4
        }
    }
    LaunchedEffect(endReached, totalItems, hasMore) {
        if (endReached && hasMore && !loading) onLoadMore()
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = gridState,
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        contentPadding = PaddingValues(start = 2.dp, end = 2.dp, bottom = 16.dp),
    ) {
        days.forEach { day ->
            if (showHeaders) {
                item(key = "day-${day.epochDay}", span = { GridItemSpan(maxLineSpan) }) {
                    DayHeader(
                        title = day.title,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
            items(items = day.items, key = { it.id }) { item ->
                MediaTile(
                    item = item,
                    favorite = item.id in favorites,
                    selectionMode = selection.active,
                    selected = selection.isSelected(item.id),
                    onClick = { onClick(item) },
                    onLongClick = { onLongClick(item) },
                    modifier = Modifier.aspectRatio(1f),
                )
            }
        }
        if (hasMore) {
            item(key = "load-more-footer", span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !loading, onClick = onLoadMore)
                        .padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = palette.accent,
                        )
                    } else {
                        Text(
                            text = "点击加载更多",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                        )
                    }
                }
            }
        }
    }
}
