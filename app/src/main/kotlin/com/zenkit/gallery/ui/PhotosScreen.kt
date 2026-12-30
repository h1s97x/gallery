package com.zenkit.gallery.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.gallery.domain.DateJumpIndex
import com.zenkit.gallery.domain.DateRangeFormatter
import com.zenkit.gallery.domain.GridColumns
import com.zenkit.gallery.domain.MediaFilter
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.MediaSearch
import com.zenkit.gallery.domain.TimelineBuckets
import com.zenkit.gallery.domain.TimelineGrouper
import com.zenkit.gallery.domain.TimelineMonth
import com.zenkit.gallery.domain.TimelineScale
import com.zenkit.gallery.domain.TimelineYear
import com.zenkit.gallery.ui.components.EmptyState
import com.zenkit.gallery.ui.components.FilterPill
import com.zenkit.gallery.ui.components.GalleryIcons
import com.zenkit.gallery.ui.components.LoadingBlock
import com.zenkit.gallery.ui.components.LocalImageLoader
import com.zenkit.gallery.ui.components.MediaGrid
import com.zenkit.gallery.ui.components.PartialAccessBanner
import com.zenkit.gallery.ui.components.RoundIconButton
import com.zenkit.gallery.ui.components.ShimmerBox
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
    onShareSelected: () -> Unit,
    onMoveSelected: () -> Unit,
    onCycleScale: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onSetScale: (TimelineScale) -> Unit,
    onToggleImmersive: () -> Unit,
    onToggleDateHeaders: () -> Unit,
    onEnterSelection: () -> Unit,
    onSearchQuery: (String) -> Unit,
    onClearSearch: () -> Unit,
    onOpenBucket: (String, List<MediaItem>) -> Unit,
    partialAccess: Boolean,
    onManageAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    val selectable = state.visiblePhotos
    val allSelected = selectable.isNotEmpty() && state.selection.selected.containsAll(selectable.map { it.id })
    var menuOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var dateDialogOpen by remember { mutableStateOf(false) }
    var pendingJumpEpochDay by remember { mutableStateOf<Long?>(null) }
    val searching = state.searchQuery.isNotBlank()

    // 月 / 年视图的数据源：跟随当前筛选与收藏
    val timelineSource = remember(
        state.allItems,
        state.privateSourceIds,
        state.filter,
        state.favorites,
        state.visiblePhotos,
    ) {
        val all = state.visibleAllItems
        when (state.filter) {
            MediaFilter.ALL -> all.ifEmpty { state.visiblePhotos }
            MediaFilter.IMAGES -> all.filter { !it.isVideo }.ifEmpty { state.visiblePhotos.filter { !it.isVideo } }
            MediaFilter.VIDEOS -> all.filter { it.isVideo }.ifEmpty { state.visiblePhotos.filter { it.isVideo } }
            MediaFilter.FAVORITES -> all.filter { it.id in state.favorites }.ifEmpty { state.visiblePhotos }
        }
    }
    // 本地搜索作用于完整加载列表（不只当前已分页的照片），日 / 月 / 年视图共用
    val displaySource = remember(timelineSource, state.searchQuery) {
        MediaSearch.filter(timelineSource, state.searchQuery)
    }
    val dayItems = displaySource
    val days = remember(dayItems) { TimelineGrouper.group(dayItems) }
    val dateIndex = remember(dayItems) { DateJumpIndex.build(dayItems) }

    val phase = when {
        !state.photos.loaded && state.photosLoading -> PhotosPhase.LOADING
        state.photos.loaded && dayItems.isEmpty() -> PhotosPhase.EMPTY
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
    // 切换筛选 / 搜索关键字变化时回到顶部
    LaunchedEffect(state.filter, state.searchQuery) {
        if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) {
            runCatching { gridState.scrollToItem(0) }
        }
    }
    // 日期定位：切到日视图后滚动到对应日期头（或当日第一条）
    LaunchedEffect(pendingJumpEpochDay, days, state.timelineScale, state.showDateHeaders) {
        val target = pendingJumpEpochDay ?: return@LaunchedEffect
        if (state.timelineScale != TimelineScale.DAY) return@LaunchedEffect
        val targetIndex = DateJumpIndex.gridIndex(days, target, state.showDateHeaders)
        if (targetIndex == null) {
            pendingJumpEpochDay = null
            return@LaunchedEffect
        }
        withFrameNanos { }
        runCatching { gridState.scrollToItem(targetIndex) }
        pendingJumpEpochDay = null
    }

    // 双指缩放：放大一次切到更细粒度，缩小一次切到更粗粒度
    val zoomIn by rememberUpdatedState(onZoomIn)
    val zoomOut by rememberUpdatedState(onZoomOut)
    val headerVisible = !state.immersive || state.selection.active

    Column(modifier = modifier.fillMaxSize().background(palette.background)) {
        if (headerVisible) {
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
                        onShare = onShareSelected,
                        onDelete = onDeleteSelected,
                        onMove = onMoveSelected,
                    )
                } else {
                    PhotosHeader(
                        state = state,
                        menuOpen = menuOpen,
                        onMenuOpenChange = { menuOpen = it },
                        subtitleItems = displaySource,
                        searchOpen = searchOpen,
                        onSearchOpenChange = { open ->
                            searchOpen = open
                            if (!open && state.searchQuery.isNotEmpty()) onClearSearch()
                        },
                        onSearchQuery = onSearchQuery,
                        onClearSearch = onClearSearch,
                        onOpenDateJump = { dateDialogOpen = true },
                        onFilter = onFilter,
                        onRefresh = onRefresh,
                        onColumns = onColumns,
                        onSetScale = onSetScale,
                        onToggleImmersive = onToggleImmersive,
                        onToggleDateHeaders = onToggleDateHeaders,
                        onEnterSelection = onEnterSelection,
                        partialAccess = partialAccess,
                        onManageAccess = onManageAccess,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .graphicsLayer {
                    alpha = contentAlpha.value
                    translationY = contentShift.value * 18.dp.toPx()
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var accumulated = 1f
                        var triggered = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.count { it.pressed }
                            if (pressed == 0) break
                            if (pressed >= 2) {
                                val zoom = event.calculateZoom()
                                if (zoom != 1f) {
                                    accumulated *= zoom
                                    if (!triggered && accumulated >= 1.25f) {
                                        triggered = true
                                        zoomIn()
                                    } else if (!triggered && accumulated <= 0.8f) {
                                        triggered = true
                                        zoomOut()
                                    }
                                }
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            when (phase) {
                PhotosPhase.LOADING -> LoadingBlock("正在读取相册…")
                PhotosPhase.EMPTY -> if (searching) EmptySearch() else EmptyPhotos(filter = state.filter)
                PhotosPhase.CONTENT -> {
                    AnimatedContent(
                        targetState = state.timelineScale,
                        transitionSpec = {
                            fadeIn(GalleryMotion.mediumTween()) togetherWith fadeOut(GalleryMotion.fastTween())
                        },
                        modifier = Modifier.fillMaxSize(),
                        label = "timelineScale",
                    ) { scale ->
                        when (scale) {
                            TimelineScale.DAY -> {
                                MediaGrid(
                                    days = days,
                                    showHeaders = state.showDateHeaders,
                                    columns = state.columns.columns,
                                    favorites = state.favorites,
                                    selection = state.selection,
                                    hasMore = state.photos.hasMore && state.allItems.isEmpty() && !searching,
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
                            TimelineScale.MONTH -> MonthTimeline(
                                items = displaySource,
                                onOpenMonth = onOpenBucket,
                            )
                            TimelineScale.YEAR -> YearTimeline(
                                items = displaySource,
                                onOpenYear = onOpenBucket,
                            )
                        }
                    }
                    // 左下角粒度圆钮：日 → 月 → 年 循环
                    ScaleButton(
                        label = state.timelineScale.label,
                        onClick = onCycleScale,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 18.dp, bottom = 20.dp),
                    )
                }
            }
            // 沉浸模式：右上角悬浮「更多」菜单按钮
            if (state.immersive && !state.selection.active) {
                Box(modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)) {
                    RoundIconButton(
                        icon = GalleryIcons.More,
                        contentDescription = "更多选项",
                        onClick = { menuOpen = true },
                    )
                    PhotosMoreMenu(
                        expanded = menuOpen,
                        onDismiss = { menuOpen = false },
                        state = state,
                        onColumns = onColumns,
                        onSetScale = onSetScale,
                        onToggleImmersive = onToggleImmersive,
                        onToggleDateHeaders = onToggleDateHeaders,
                        onEnterSelection = onEnterSelection,
                    )
                }
            }
        }
    }
    if (dateDialogOpen) {
        DateJumpDialog(
            index = dateIndex,
            onPick = { epochDay ->
                dateDialogOpen = false
                if (state.timelineScale != TimelineScale.DAY) onSetScale(TimelineScale.DAY)
                pendingJumpEpochDay = epochDay
            },
            onDismiss = { dateDialogOpen = false },
        )
    }
}

@Composable
private fun PhotosHeader(
    state: GalleryUiState,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    subtitleItems: List<MediaItem>,
    searchOpen: Boolean,
    onSearchOpenChange: (Boolean) -> Unit,
    onSearchQuery: (String) -> Unit,
    onClearSearch: () -> Unit,
    onOpenDateJump: () -> Unit,
    onFilter: (MediaFilter) -> Unit,
    onRefresh: () -> Unit,
    onColumns: (GridColumns) -> Unit,
    onSetScale: (TimelineScale) -> Unit,
    onToggleImmersive: () -> Unit,
    onToggleDateHeaders: () -> Unit,
    onEnterSelection: () -> Unit,
    partialAccess: Boolean,
    onManageAccess: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
    val range = remember(subtitleItems) { DateRangeFormatter.rangeText(subtitleItems) }
    val subtitle = when {
        state.searchQuery.isNotBlank() -> "搜索到 ${subtitleItems.size} 项"
        state.photosLoading && !state.photos.loaded -> "正在读取…"
        range.isNotEmpty() -> range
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
                icon = GalleryIcons.Search,
                contentDescription = "搜索照片",
                onClick = { onSearchOpenChange(!searchOpen) },
                tint = if (searchOpen || state.searchQuery.isNotBlank()) palette.accent else null,
                background = if (searchOpen || state.searchQuery.isNotBlank()) palette.accentSoft else null,
                bordered = !(searchOpen || state.searchQuery.isNotBlank()),
            )
            Spacer(Modifier.width(8.dp))
            RoundIconButton(
                icon = GalleryIcons.Calendar,
                contentDescription = "按日期定位",
                onClick = onOpenDateJump,
            )
            Spacer(Modifier.width(8.dp))
            RoundIconButton(
                icon = GalleryIcons.Refresh,
                contentDescription = "刷新",
                onClick = onRefresh,
                spinning = state.photosLoading,
            )
            Spacer(Modifier.width(8.dp))
            Box {
                RoundIconButton(
                    icon = GalleryIcons.More,
                    contentDescription = "更多选项",
                    onClick = { onMenuOpenChange(true) },
                )
                PhotosMoreMenu(
                    expanded = menuOpen,
                    onDismiss = { onMenuOpenChange(false) },
                    state = state,
                    onColumns = onColumns,
                    onSetScale = onSetScale,
                    onToggleImmersive = onToggleImmersive,
                    onToggleDateHeaders = onToggleDateHeaders,
                    onEnterSelection = onEnterSelection,
                )
            }
        }
        if (searchOpen || state.searchQuery.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchQuery,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                placeholder = {
                    Text(
                        text = "搜索文件名、相册、日期或类型",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = GalleryIcons.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = palette.muted,
                    )
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = onClearSearch, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = GalleryIcons.Close,
                                contentDescription = "清空搜索",
                                modifier = Modifier.size(16.dp),
                                tint = palette.muted,
                            )
                        }
                    }
                },
                singleLine = true,
                shape = GalleryShapes.Pill,
                textStyle = MaterialTheme.typography.bodyMedium,
            )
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

/** 右上角三点菜单：视图粒度 / 沉浸视图 / 日期视图 / 选择 / 网格密度。 */
@Composable
private fun PhotosMoreMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    state: GalleryUiState,
    onColumns: (GridColumns) -> Unit,
    onSetScale: (TimelineScale) -> Unit,
    onToggleImmersive: () -> Unit,
    onToggleDateHeaders: () -> Unit,
    onEnterSelection: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceHigh,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 10.dp,
        tonalElevation = 0.dp,
    ) {
        Text(
            text = "视图",
            style = MaterialTheme.typography.labelSmall,
            color = palette.muted,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 2.dp),
        )
        MenuCheckRow("日视图", state.timelineScale == TimelineScale.DAY) {
            onDismiss()
            onSetScale(TimelineScale.DAY)
        }
        MenuCheckRow("月视图", state.timelineScale == TimelineScale.MONTH) {
            onDismiss()
            onSetScale(TimelineScale.MONTH)
        }
        MenuCheckRow("年视图", state.timelineScale == TimelineScale.YEAR) {
            onDismiss()
            onSetScale(TimelineScale.YEAR)
        }
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)
        MenuCheckRow("沉浸视图", state.immersive) {
            onDismiss()
            onToggleImmersive()
        }
        MenuCheckRow("日期视图", state.showDateHeaders) {
            onDismiss()
            onToggleDateHeaders()
        }
        MenuCheckRow("选择", state.selection.active) {
            onDismiss()
            onEnterSelection()
        }
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)
        Text(
            text = "网格密度",
            style = MaterialTheme.typography.labelSmall,
            color = palette.muted,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 2.dp),
        )
        GridColumns.entries.forEach { option ->
            MenuCheckRow("${option.columns} 列", state.columns == option) {
                onDismiss()
                onColumns(option)
            }
        }
    }
}

@Composable
private fun MenuCheckRow(text: String, checked: Boolean, onClick: () -> Unit) {
    val palette = LocalGalleryPalette.current
    DropdownMenuItem(
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.text,
                )
                if (checked) {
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
        onClick = onClick,
    )
}

/** 左下角粒度圆钮：显示当前粒度（日 / 月 / 年），点按循环切换。 */
@Composable
private fun ScaleButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalGalleryPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(48.dp)
            .pressBounce(interactionSource, pressedScale = 0.88f)
            .shadow(
                elevation = 8.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.18f),
                spotColor = Color.Black.copy(alpha = 0.22f),
            )
            .clip(CircleShape)
            .background(palette.surfaceHigh)
            .border(1.dp, palette.hairline, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.accent.copy(alpha = 0.2f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .semantics { contentDescription = "切换时间轴视图，当前$label 视图" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = palette.text,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** 月视图：两列月卡（封面大图 +「12月 › 1日–31日」式标题）。 */
@Composable
private fun MonthTimeline(
    items: List<MediaItem>,
    onOpenMonth: (String, List<MediaItem>) -> Unit,
) {
    val months = remember(items) { TimelineBuckets.months(items) }
    if (months.isEmpty()) {
        EmptyState(
            icon = GalleryIcons.PhotosTab,
            title = "暂无照片或视频",
            description = "相机拍照、截屏或保存图片后，会显示在这里",
            modifier = Modifier.padding(bottom = 60.dp),
        )
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        itemsIndexed(items = months, key = { _, month -> month.key }) { _, month ->
            MonthCard(
                month = month,
                onClick = { onOpenMonth("${month.year}年${month.title}", month.items) },
            )
        }
    }
}

@Composable
private fun MonthCard(month: TimelineMonth, onClick: () -> Unit) {
    val palette = LocalGalleryPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val cover = rememberMediaCover(month.cover)
    val shape = GalleryShapes.Cover
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.86f)
            .pressBounce(interactionSource, pressedScale = 0.96f)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.2f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "${month.year}年${month.title}，${month.itemCount} 项"
            },
    ) {
        MediaCover(
            bitmap = cover,
            isVideo = month.cover.isVideo,
            durationMs = month.cover.durationMs,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x00000000), Color(0x33000000), Color(0xB3000000)),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = month.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
                if (month.rangeLabel.isNotEmpty()) {
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "› ${month.rangeLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.86f),
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${month.year}年 · ${month.itemCount} 项",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
            )
        }
    }
}

/** 年视图：大年卡「2026年」。 */
@Composable
private fun YearTimeline(
    items: List<MediaItem>,
    onOpenYear: (String, List<MediaItem>) -> Unit,
) {
    val years = remember(items) { TimelineBuckets.years(items) }
    if (years.isEmpty()) {
        EmptyState(
            icon = GalleryIcons.PhotosTab,
            title = "暂无照片或视频",
            description = "相机拍照、截屏或保存图片后，会显示在这里",
            modifier = Modifier.padding(bottom = 60.dp),
        )
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(1),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        itemsIndexed(items = years, key = { _, year -> year.key }) { _, year ->
            YearCard(
                year = year,
                onClick = { onOpenYear(year.title, year.items) },
            )
        }
    }
}

@Composable
private fun YearCard(year: TimelineYear, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val cover = rememberMediaCover(year.cover)
    val shape = GalleryShapes.Card
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .pressBounce(interactionSource, pressedScale = 0.97f)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.2f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "${year.title}，${year.itemCount} 项"
            },
    ) {
        MediaCover(
            bitmap = cover,
            isVideo = year.cover.isVideo,
            durationMs = year.cover.durationMs,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x14000000), Color(0x40000000), Color(0xCC000000)),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Text(
                text = year.title,
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 34.sp),
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${year.itemCount} 项",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.84f),
            )
        }
    }
}

@Composable
private fun rememberMediaCover(cover: MediaItem): ImageBitmap? {
    val loader = LocalImageLoader.current
    val bitmap by produceState<ImageBitmap?>(
        initialValue = loader.peekThumb(cover.id, cover.isVideo)?.asImageBitmap(),
        cover.id,
        cover.isVideo,
    ) {
        value = loader.loadThumb(cover.id, cover.isVideo)?.asImageBitmap()
    }
    return bitmap
}

@Composable
private fun MediaCover(
    bitmap: ImageBitmap?,
    isVideo: Boolean,
    durationMs: Long,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    val alpha by animateFloatAsState(
        targetValue = if (bitmap != null) 1f else 0f,
        animationSpec = tween(durationMillis = 240, easing = GalleryMotion.StandardEasing),
        label = "coverAlpha",
    )
    val scale by animateFloatAsState(
        targetValue = if (bitmap != null) 1f else 1.06f,
        animationSpec = tween(durationMillis = 360, easing = GalleryMotion.StandardEasing),
        label = "coverScale",
    )
    Box(modifier = modifier.background(palette.thumbPlaceholder), contentAlignment = Alignment.Center) {
        if (bitmap == null) {
            ShimmerBox(Modifier.fillMaxSize())
            Icon(
                imageVector = if (isVideo) GalleryIcons.Play else GalleryIcons.PhotosTab,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = palette.muted.copy(alpha = 0.45f),
            )
        } else {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        this.alpha = alpha
                        scaleX = scale
                        scaleY = scale
                    },
                contentScale = ContentScale.Crop,
            )
        }
        if (isVideo) {
            com.zenkit.gallery.ui.components.VideoBadge(
                durationMs = durationMs,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
            )
        }
    }
}

/** 多选模式顶栏：关闭 / 已选 N 项（数字切换带翻动动画）/ 全选胶囊 / 移动 / 分享 / 删除。 */
@Composable
fun SelectionTopBar(
    count: Int,
    allSelected: Boolean,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onMove: (() -> Unit)? = null,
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
        if (onMove != null) {
            RoundIconButton(
                icon = GalleryIcons.Folder,
                contentDescription = "移动到相册",
                onClick = onMove,
                tint = palette.accent,
                background = palette.accentSoft,
                bordered = false,
            )
            Spacer(Modifier.width(8.dp))
        }
        RoundIconButton(
            icon = GalleryIcons.Share,
            contentDescription = "分享所选",
            onClick = onShare,
            tint = palette.accent,
            background = palette.accentSoft,
            bordered = false,
        )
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

@Composable
private fun EmptySearch() {
    EmptyState(
        icon = GalleryIcons.Search,
        title = "没有找到匹配的内容",
        description = "试试文件名、相册名、日期，或「视频」「GIF」「实况」等关键词",
        modifier = Modifier.padding(bottom = 60.dp),
    )
}

fun filterLabel(filter: MediaFilter): String = when (filter) {
    MediaFilter.ALL -> "全部"
    MediaFilter.IMAGES -> "图片"
    MediaFilter.VIDEOS -> "视频"
    MediaFilter.FAVORITES -> "收藏"
}
