package com.zenkit.gallery.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.TimelineDay
import com.zenkit.gallery.ui.components.EmptyState
import com.zenkit.gallery.ui.components.GalleryIcons
import com.zenkit.gallery.ui.components.LoadingBlock
import com.zenkit.gallery.ui.components.MediaGrid
import com.zenkit.gallery.ui.components.RoundIconButton
import com.zenkit.gallery.ui.theme.GalleryMotion
import com.zenkit.gallery.ui.theme.LocalGalleryPalette
import kotlinx.coroutines.launch

private enum class DetailPhase { LOADING, EMPTY, CONTENT }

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
    onShareSelected: () -> Unit,
    onMoveSelected: () -> Unit,
    onRename: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    BackHandler {
        if (state.selection.active) onClearSelection() else onBack()
    }
    val album = remember(state.albums, route.bucketId, route.virtual) {
        if (route.virtual) null else state.albums.firstOrNull { it.bucketId == route.bucketId }
    }
    val items = state.visibleAlbumItems
    val allSelected = items.isNotEmpty() && state.selection.selected.containsAll(items.map { it.id })
    val subtitle = when {
        route.virtual -> "${items.size} 项"
        !state.albumItems.loaded && state.albumLoading -> "正在读取…"
        album != null -> "${album.itemCount} 项"
        else -> "${items.size} 项"
    }
    val phase = when {
        !state.albumItems.loaded && state.albumLoading -> DetailPhase.LOADING
        state.albumItems.loaded && items.isEmpty() -> DetailPhase.EMPTY
        else -> DetailPhase.CONTENT
    }

    // 进入相册详情时从右侧轻滑淡入
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enter.animateTo(1f, GalleryMotion.enterTween())
    }
    val contentAlpha = remember { Animatable(1f) }
    val contentShift = remember { Animatable(0f) }
    LaunchedEffect(phase) {
        contentAlpha.snapTo(0f)
        contentShift.snapTo(1f)
        launch { contentAlpha.animateTo(1f, GalleryMotion.mediumTween()) }
        contentShift.animateTo(0f, GalleryMotion.enterTween())
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .graphicsLayer {
                alpha = enter.value
                translationX = (1f - enter.value) * 36.dp.toPx()
            },
    ) {
        AnimatedContent(
            targetState = state.selection.active,
            transitionSpec = {
                (fadeIn(GalleryMotion.mediumTween()) + slideInVertically(GalleryMotion.mediumTween()) { -it / 3 }) togetherWith
                    (fadeOut(GalleryMotion.fastTween()) + slideOutVertically(GalleryMotion.fastTween()) { -it / 4 })
            },
            label = "albumTopBar",
        ) { selecting ->
            if (selecting) {
                SelectionTopBar(
                    count = state.selection.count,
                    allSelected = allSelected,
                    onClose = onClearSelection,
                    onSelectAll = onSelectAll,
                    onShare = onShareSelected,
                    onDelete = onDeleteSelected,
                    onMove = onMoveSelected,
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 16.dp, top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RoundIconButton(
                        icon = GalleryIcons.Back,
                        contentDescription = "返回",
                        onClick = onBack,
                    )
                    Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(
                            text = route.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AnimatedContent(
                            targetState = subtitle,
                            transitionSpec = {
                                fadeIn(GalleryMotion.mediumTween()) togetherWith fadeOut(GalleryMotion.fastTween())
                            },
                            label = "albumSubtitle",
                        ) { text ->
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.muted,
                            )
                        }
                    }
                    if (!route.virtual) {
                        RoundIconButton(
                            icon = GalleryIcons.Edit,
                            contentDescription = "重命名相册",
                            onClick = onRename,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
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
                DetailPhase.LOADING -> LoadingBlock("正在读取相册…")
                DetailPhase.EMPTY -> EmptyState(
                    icon = GalleryIcons.AlbumsTab,
                    title = "这个相册是空的",
                    description = "相册里的照片或视频被移走后，会显示在这里",
                    modifier = Modifier.padding(bottom = 60.dp),
                )
                DetailPhase.CONTENT -> {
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
