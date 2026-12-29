package com.zenkit.gallery.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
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
import com.zenkit.gallery.ui.components.PartialAccessBanner
import com.zenkit.gallery.ui.components.RoundIconButton
import com.zenkit.gallery.ui.components.pressBounce
import com.zenkit.gallery.ui.components.rememberHaptics
import com.zenkit.gallery.ui.theme.GalleryMotion
import com.zenkit.gallery.ui.theme.GalleryShapes
import com.zenkit.gallery.ui.theme.LocalGalleryPalette
import kotlinx.coroutines.launch

private enum class PhotosPhase { LOADING, EMPTY, CONTENT }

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
    partialAccess: Boolean,
    onManageAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    val selectable = state.photos.items
    val allSelected = selectable.isNotEmpty() && state.selection.selected.containsAll(selectable.map { it.id })

    val phase = when {
        !state.photos.loaded && state.photosLoading -> PhotosPhase.LOADING
        state.photos.loaded && selectable.isEmpty() -> PhotosPhase.EMPTY
        else -> PhotosPhase.CONTENT
    }
    // 筛选切换 / 首次加载完成时，内容区轻微淡入上浮
    val contentAlpha = remember { Animatable(1f) }
    val contentShift = remember { Animatable(0f) }
    LaunchedEffect(state.filter, phase) {
        contentAlpha.snapTo(0f)
        contentShift.snapTo(1f)
        launch { contentAlpha.animateTo(1f, GalleryMotion.mediumTween()) }
        contentShift.animateTo(0f, GalleryMotion.enterTween())
    }
    // 切换筛选回到顶部
    LaunchedEffect(state.filter) {
        if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) {
            runCatching { gridState.scrollToItem(0) }
        }
    }

    Column(modifier = modifier.fillMaxSize().background(palette.background)) {
        AnimatedContent(
            targetState = state.selection.active,
            transitionSpec = {
                (fadeIn(GalleryMotion.mediumTween()) + slideInVertically(GalleryMotion.mediumTween()) { -it / 3 }) togetherWith
                    (fadeOut(GalleryMotion.fastTween()) + slideOutVertically(GalleryMotion.fastTween()) { -it / 4 })
            },
            label = "photosTopBar",
        ) { selecting ->
            if (selecting) {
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
                    partialAccess = partialAccess,
                    onManageAccess = onManageAccess,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .graphicsLayer {
                    alpha = contentAlpha.value
                    translationY = contentShift.value * 18.dp.toPx()
                },
            contentAlignment = Alignment.Center,
        ) {
            when (phase) {
                PhotosPhase.LOADING -> LoadingBlock("正在读取相册…")
                PhotosPhase.EMPTY -> EmptyPhotos(filter = state.filter)
                PhotosPhase.CONTENT -> {
                    val items = state.photos.items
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
    partialAccess: Boolean,
    onManageAccess: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
    var menuOpen by remember { mutableStateOf(false) }
    val subtitle = when {
        state.photosLoading && !state.photos.loaded -> "正在读取…"
        state.filter == MediaFilter.FAVORITES -> "收藏 ${state.favorites.size} 项"
        state.totalCount >= 0 -> "共 ${state.totalCount} 项"
        else -> "本地照片与视频"
    }
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "照片",
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.text,
                )
                Spacer(Modifier.height(2.dp))
                AnimatedContent(
                    targetState = subtitle,
                    transitionSpec = {
                        fadeIn(GalleryMotion.mediumTween()) togetherWith fadeOut(GalleryMotion.fastTween())
                    },
                    label = "photosSubtitle",
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
            }
            RoundIconButton(
                icon = GalleryIcons.Refresh,
                contentDescription = "刷新",
                onClick = onRefresh,
                spinning = state.photosLoading,
            )
            Spacer(Modifier.width(8.dp))
            Box {
                RoundIconButton(
                    icon = GalleryIcons.Grid,
                    contentDescription = "网格密度",
                    onClick = { menuOpen = true },
                )
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = palette.surfaceHigh,
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 10.dp,
                    tonalElevation = 0.dp,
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
        Spacer(Modifier.height(12.dp))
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
        if (partialAccess) {
            Spacer(Modifier.height(8.dp))
            PartialAccessBanner(
                onManage = onManageAccess,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
    }
}

/** 多选模式顶栏：关闭 / 已选 N 项（数字切换带翻动动画）/ 全选胶囊 / 删除。 */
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
    val haptics = rememberHaptics()
    val selectAllInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(
            icon = GalleryIcons.Close,
            contentDescription = "退出多选",
            onClick = onClose,
        )
        Spacer(Modifier.width(10.dp))
        AnimatedContent(
            targetState = count,
            transitionSpec = {
                (fadeIn(GalleryMotion.fastTween()) + slideInVertically(GalleryMotion.mediumTween()) { it / 2 }) togetherWith
                    (fadeOut(GalleryMotion.fastTween()) + slideOutVertically(GalleryMotion.fastTween()) { -it / 2 })
            },
            modifier = Modifier.weight(1f),
            label = "selectionCount",
        ) { value ->
            Text(
                text = "已选 $value 项",
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
                maxLines = 1,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Box(
            modifier = Modifier
                .pressBounce(selectAllInteraction, pressedScale = 0.92f)
                .clip(GalleryShapes.Pill)
                .background(palette.accentSoft)
                .clickable(
                    interactionSource = selectAllInteraction,
                    indication = ripple(color = palette.onAccentSoft.copy(alpha = 0.2f)),
                    role = Role.Button,
                    onClick = {
                        haptics.tick()
                        onSelectAll()
                    },
                )
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = allSelected,
                transitionSpec = { fadeIn(GalleryMotion.fastTween()) togetherWith fadeOut(GalleryMotion.fastTween()) },
                label = "selectAllLabel",
            ) { all ->
                Text(
                    text = if (all) "取消全选" else "全选",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.onAccentSoft,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        RoundIconButton(
            icon = GalleryIcons.Trash,
            contentDescription = "删除所选",
            onClick = onDelete,
            tint = palette.danger,
            background = palette.dangerSoft,
            bordered = false,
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
