package com.zenkit.gallery.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.zenkit.gallery.domain.AdaptiveLayout
import com.zenkit.gallery.domain.MediaClassifier
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.SelectionState
import com.zenkit.gallery.domain.TimelineDay
import com.zenkit.gallery.ui.theme.GalleryMotion
import com.zenkit.gallery.ui.theme.GalleryShapes
import com.zenkit.gallery.ui.theme.LocalGalleryPalette

/**
 * 单个媒体缩略图格子：圆角裁切 + 加载闪光占位 + 图片渐显 + 按压回弹；
 * 多选模式下选中项缩小并高亮、未选中项压暗，右上角选择圈弹入。
 */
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
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val thumb by produceState<ImageBitmap?>(
        initialValue = loader.peekThumb(item.id, item.isVideo)?.asImageBitmap(),
        item.id,
        item.isVideo,
    ) {
        value = loader.loadThumb(item.id, item.isVideo)?.asImageBitmap()
    }

    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = GalleryMotion.PressSpring,
        label = "tilePress",
    )
    val selectionScale by animateFloatAsState(
        targetValue = if (selectionMode && selected) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
        label = "tileSelection",
    )
    val corner by animateDpAsState(
        targetValue = if (selectionMode && selected) 16.dp else 10.dp,
        animationSpec = GalleryMotion.mediumTween(),
        label = "tileCorner",
    )
    val dim by animateFloatAsState(
        targetValue = if (selectionMode && !selected) 0.42f else 0f,
        animationSpec = GalleryMotion.mediumTween(),
        label = "tileDim",
    )
    val tint by animateFloatAsState(
        targetValue = if (selectionMode && selected) 0.18f else 0f,
        animationSpec = GalleryMotion.mediumTween(),
        label = "tileTint",
    )
    val thumbAlpha by animateFloatAsState(
        targetValue = if (thumb != null) 1f else 0f,
        animationSpec = tween(durationMillis = 240, easing = GalleryMotion.StandardEasing),
        label = "thumbAlpha",
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (thumb != null) 1f else 1.08f,
        animationSpec = tween(durationMillis = 360, easing = GalleryMotion.StandardEasing),
        label = "thumbScale",
    )

    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val s = pressScale * selectionScale
                scaleX = s
                scaleY = s
            }
            .clip(shape)
            .background(palette.thumbPlaceholder)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.22f)),
                onClick = {
                    if (selectionMode) haptics.tick()
                    onClick()
                },
                onLongClick = {
                    haptics.longPress()
                    onLongClick()
                },
            )
            .semantics {
                val type = when {
                    item.isVideo -> "视频"
                    MediaClassifier.isGif(item) -> "GIF 动图"
                    MediaClassifier.isLivePhoto(item) -> "实况照片"
                    else -> "图片"
                }
                val fav = if (favorite && !selectionMode) "，已收藏" else ""
                contentDescription = "$type ${item.displayName}$fav"
                if (selectionMode) {
                    this.selected = selected
                    stateDescription = if (selected) "已选中" else "未选中"
                }
            },
    ) {
        if (thumb == null) {
            ShimmerBox(Modifier.fillMaxSize())
        }
        thumb?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = thumbAlpha
                        scaleX = thumbScale
                        scaleY = thumbScale
                    },
                contentScale = ContentScale.Crop,
            )
        } ?: Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (item.isVideo) GalleryIcons.Play else GalleryIcons.PhotosTab,
                contentDescription = null,
                modifier = Modifier.size(26.dp),
                tint = palette.muted.copy(alpha = 0.45f),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = dim }
                .background(Color.Black),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = tint }
                .background(palette.accent),
        )
        if (favorite && !selectionMode) {
            FavoriteMark(Modifier.align(Alignment.TopStart).padding(5.dp))
        }
        if (item.isVideo) {
            VideoBadge(
                durationMs = item.durationMs,
                modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp),
            )
        } else if (MediaClassifier.isGif(item)) {
            TypeBadge(
                text = "GIF",
                modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp),
            )
        } else if (MediaClassifier.isLivePhoto(item)) {
            TypeBadge(
                text = "实况",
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
 * 圆角磁贴 + 细间距，条目带入场淡入与位置变化动画；滚动到接近底部时通过 onLoadMore 触发分页加载。
 */
@OptIn(ExperimentalFoundationApi::class)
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
    val effectiveColumns = AdaptiveLayout.photoColumns(LocalConfiguration.current.screenWidthDp, columns)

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
        columns = GridCells.Fixed(effectiveColumns),
        state = gridState,
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 20.dp),
    ) {
        days.forEach { day ->
            if (showHeaders) {
                item(key = "day-${day.epochDay}", span = { GridItemSpan(maxLineSpan) }) {
                    DayHeader(
                        title = day.title,
                        count = day.items.size,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .animateItem(fadeInSpec = tween(220)),
                    )
                }
            }
            itemsIndexed(
                items = day.items,
                key = { _, item -> item.id },
            ) { index, item ->
                MediaTile(
                    item = item,
                    favorite = item.id in favorites,
                    selectionMode = selection.active,
                    selected = selection.isSelected(item.id),
                    onClick = { onClick(item) },
                    onLongClick = { onLongClick(item) },
                    modifier = Modifier
                        .aspectRatio(1f)
                        .animateItem(
                            fadeInSpec = tween(
                                durationMillis = 240,
                                delayMillis = if (index < effectiveColumns * 3) (index % effectiveColumns) * 24 else 0,
                                easing = GalleryMotion.StandardEasing,
                            ),
                            fadeOutSpec = tween(160),
                        ),
                )
            }
        }
        if (hasMore) {
            item(key = "load-more-footer", span = { GridItemSpan(maxLineSpan) }) {
                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .pressBounce(interactionSource, pressedScale = 0.94f, enabled = !loading)
                            .clip(GalleryShapes.Pill)
                            .background(palette.surface)
                            .border(1.dp, palette.hairline, GalleryShapes.Pill)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(color = palette.accent.copy(alpha = 0.2f)),
                                enabled = !loading,
                                onClick = onLoadMore,
                            )
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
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
}
