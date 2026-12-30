package com.zenkit.gallery.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.gallery.domain.AdaptiveLayout
import com.zenkit.gallery.domain.Album
import com.zenkit.gallery.domain.AlbumSort
import com.zenkit.gallery.domain.MediaFormatter
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.MediaTypeGroup
import com.zenkit.gallery.domain.PinnedAlbum
import com.zenkit.gallery.ui.components.EmptyState
import com.zenkit.gallery.ui.components.GalleryIcons
import com.zenkit.gallery.ui.components.LoadingBlock
import com.zenkit.gallery.ui.components.LocalImageLoader
import com.zenkit.gallery.ui.components.PartialAccessBanner
import com.zenkit.gallery.ui.components.RoundIconButton
import com.zenkit.gallery.ui.components.ShimmerBox
import com.zenkit.gallery.ui.components.VideoBadge
import com.zenkit.gallery.ui.components.pressBounce
import com.zenkit.gallery.ui.components.rememberHaptics
import com.zenkit.gallery.ui.theme.GalleryMotion
import com.zenkit.gallery.ui.theme.GalleryShapes
import com.zenkit.gallery.ui.theme.LocalGalleryPalette

/** 12 格基础网格：置顶 3 / 4 列、类型与相册 2 / 3 / 4 列都通过 span 均分。 */
private const val BASE_CELLS = 12

@Composable
fun AlbumsScreen(
    state: GalleryUiState,
    onOpenAlbum: (Album) -> Unit,
    onOpenVirtualAlbum: (String, List<MediaItem>) -> Unit,
    onMovePinned: (Int, Int) -> Unit,
    onOpenExtra: (ExtraScreen) -> Unit,
    onRefresh: () -> Unit,
    onSort: (AlbumSort) -> Unit,
    onCreateAlbum: (String) -> Unit,
    onRenameAlbum: (Long, String) -> Unit,
    partialAccess: Boolean,
    onManageAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    var sortMenuOpen by remember { mutableStateOf(false) }
    var reorderOpen by remember { mutableStateOf(false) }
    var createOpen by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Album?>(null) }
    val widthDp = LocalConfiguration.current.screenWidthDp
    val albumColumns = AdaptiveLayout.albumColumns(widthDp)
    val albumSpan = BASE_CELLS / albumColumns
    val pinnedColumns = if (widthDp >= 840) 4 else 3
    val pinnedSpan = BASE_CELLS / pinnedColumns
    val loadingFirst = !state.albumsLoaded && state.albums.isEmpty() && state.allItems.isEmpty()
    val subtitle = if (state.albumsLoaded) {
        "${state.albums.size} 个相册 · ${state.visibleAllItems.size} 项"
    } else {
        "正在整理…"
    }

    Column(modifier = modifier.fillMaxSize().background(palette.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "图集",
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.text,
                )
                Spacer(Modifier.height(2.dp))
                AnimatedContent(
                    targetState = subtitle,
                    transitionSpec = { fadeIn(GalleryMotion.mediumTween()) togetherWith fadeOut(GalleryMotion.fastTween()) },
                    label = "albumsSubtitle",
                ) { text ->
                    Text(text = text, style = MaterialTheme.typography.bodySmall, color = palette.muted)
                }
            }
            Spacer(Modifier.width(4.dp))
            RoundIconButton(
                icon = GalleryIcons.Plus,
                contentDescription = "新建相册",
                onClick = { createOpen = true },
            )
            Spacer(Modifier.width(4.dp))
            Box {
                RoundIconButton(
                    icon = GalleryIcons.Sort,
                    contentDescription = "相册排序：${state.albumSort.label}",
                    onClick = { sortMenuOpen = true },
                )
                DropdownMenu(
                    expanded = sortMenuOpen,
                    onDismissRequest = { sortMenuOpen = false },
                    containerColor = palette.surfaceHigh,
                    shape = GalleryShapes.Card,
                    shadowElevation = 10.dp,
                    tonalElevation = 0.dp,
                ) {
                    AlbumSort.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.text,
                                    )
                                    if (option == state.albumSort) {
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
                                sortMenuOpen = false
                                onSort(option)
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
            RoundIconButton(
                icon = GalleryIcons.Refresh,
                contentDescription = "刷新",
                onClick = onRefresh,
                spinning = !state.albumsLoaded,
            )
        }
        if (partialAccess) {
            Spacer(Modifier.height(4.dp))
            PartialAccessBanner(
                onManage = onManageAccess,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            if (loadingFirst) {
                LoadingBlock("正在整理相册…")
            } else {
                AlbumsContent(
                    state = state,
                    albumSpan = albumSpan,
                    pinnedSpan = pinnedSpan,
                    onOpenAlbum = onOpenAlbum,
                    onOpenVirtualAlbum = onOpenVirtualAlbum,
                    onOpenExtra = onOpenExtra,
                    onOpenReorder = { reorderOpen = true },
                    onRenameAlbum = { renameTarget = it },
                )
            }
        }
    }

    if (reorderOpen) {
        PinnedReorderSheet(
            order = state.pinnedOrder,
            onMove = onMovePinned,
            onDismiss = { reorderOpen = false },
        )
    }
    if (createOpen) {
        AlbumNameDialog(
            title = "新建相册",
            confirmLabel = "新建",
            onConfirm = { name ->
                createOpen = false
                onCreateAlbum(name)
            },
            onDismiss = { createOpen = false },
            isDuplicate = { name ->
                state.albums.any { it.name.equals(name, ignoreCase = true) || it.rawName.equals(name, ignoreCase = true) } ||
                    state.customAlbums.any { it.equals(name, ignoreCase = true) }
            },
        )
    }
    val target = renameTarget
    if (target != null) {
        AlbumNameDialog(
            title = "重命名相册",
            confirmLabel = "保存",
            initialName = target.rawName.ifBlank { target.name },
            onConfirm = { name ->
                renameTarget = null
                onRenameAlbum(target.bucketId, name)
            },
            onDismiss = { renameTarget = null },
            isDuplicate = { name ->
                state.albums.any {
                    it.bucketId != target.bucketId &&
                        (it.name.equals(name, ignoreCase = true) || it.rawName.equals(name, ignoreCase = true))
                }
            },
        )
    }
}

@Composable
private fun AlbumsContent(
    state: GalleryUiState,
    albumSpan: Int,
    pinnedSpan: Int,
    onOpenAlbum: (Album) -> Unit,
    onOpenVirtualAlbum: (String, List<MediaItem>) -> Unit,
    onOpenExtra: (ExtraScreen) -> Unit,
    onOpenReorder: () -> Unit,
    onRenameAlbum: (Album) -> Unit,
) {
    val palette = LocalGalleryPalette.current
    val albumColumns = (BASE_CELLS / albumSpan).coerceAtLeast(1)
    val typeGroups = remember(state.allItems, state.privateSourceIds) {
        MediaTypeGroup.entries.map { group -> group to group.items(state.visibleAllItems) }
            .filter { (_, items) -> items.isNotEmpty() }
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(BASE_CELLS),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // ---- 置顶 ----
        item(key = "header-pinned", span = { GridItemSpan(BASE_CELLS) }) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "置顶",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.text,
                    modifier = Modifier.weight(1f),
                )
                PillAction(
                    icon = GalleryIcons.Tune,
                    label = "调整",
                    onClick = onOpenReorder,
                )
            }
        }
        items(state.pinnedOrder, key = { pinned -> "pinned-${pinned.key}" }, span = { GridItemSpan(pinnedSpan) }) { pinned ->
            val items = remember(state.allItems, state.favorites, state.privateSourceIds, pinned) {
                pinned.items(state.visibleAllItems, state.favorites)
            }
            PinnedCard(
                pinned = pinned,
                items = items,
                onClick = { onOpenVirtualAlbum(pinned.label, items) },
            )
        }

        // ---- 按类型 ----
        if (typeGroups.isNotEmpty()) {
            item(key = "header-type", span = { GridItemSpan(BASE_CELLS) }) {
                SectionHeader("按类型")
            }
            typeGroups.forEach { (group, items) ->
                item(key = "type-${group.key}", span = { GridItemSpan(albumSpan) }) {
                    TypeCard(
                        group = group,
                        items = items,
                        onClick = { onOpenVirtualAlbum(group.label, items) },
                    )
                }
            }
        }

        // ---- 更多项目 ----
        item(key = "header-more", span = { GridItemSpan(BASE_CELLS) }) {
            SectionHeader(
                title = "更多项目",
                onLongClick = { onOpenExtra(ExtraScreen.PRIVATE) },
            )
        }
        item(key = "more-trash", span = { GridItemSpan(BASE_CELLS) }) {
            val subtitle = when {
                state.trashLoaded -> "${state.trash.size} 项 · 删除后保留 30 天"
                else -> "删除后保留 30 天，可恢复"
            }
            MoreRow(
                icon = GalleryIcons.History,
                title = "最近删除",
                subtitle = subtitle,
                onClick = { onOpenExtra(ExtraScreen.TRASH) },
            )
        }
        item(key = "more-cleanup", span = { GridItemSpan(BASE_CELLS) }) {
            val subtitle = if (state.cleanupLoaded) {
                val c = state.cleanup
                val count = c.bigFiles.size + c.duplicateRemovable.size + c.screenshots.size
                if (count > 0) {
                    "$count 项可清理 · 约 ${MediaFormatter.formatSize(c.bigFileBytes + c.duplicateReclaimableBytes + c.screenshotBytes)}"
                } else {
                    "没有发现可清理的大文件、重复项或截图"
                }
            } else {
                "大文件、重复项与截图"
            }
            MoreRow(
                icon = GalleryIcons.Clean,
                title = "清理建议",
                subtitle = subtitle,
                onClick = { onOpenExtra(ExtraScreen.CLEANUP) },
            )
        }
        if (!state.vaultHiddenEntry) {
            item(key = "more-private", span = { GridItemSpan(BASE_CELLS) }) {
                val subtitle = when {
                    state.privateEntries.isNotEmpty() -> "${state.privateEntries.size} 项 · 加密保存在应用私有目录"
                    state.vaultConfigured -> "已加锁 · 加密保存在应用私有目录"
                    else -> "加密保存在应用私有目录"
                }
                MoreRow(
                    icon = GalleryIcons.Lock,
                    title = "私密图集",
                    subtitle = subtitle,
                    onClick = { onOpenExtra(ExtraScreen.PRIVATE) },
                )
            }
        }
        item(key = "more-locations", span = { GridItemSpan(BASE_CELLS) }) {
            val subtitle = when {
                !state.locationsLoaded -> "按拍摄地点自动分组建图集"
                state.locationAlbums.isEmpty() -> "没有带位置信息的照片"
                else -> "${state.locationAlbums.size} 个地点"
            }
            MoreRow(
                icon = GalleryIcons.Pin,
                title = "地点",
                subtitle = subtitle,
                onClick = { onOpenExtra(ExtraScreen.LOCATIONS) },
            )
        }

        // ---- 相册（按文件夹） ----
        item(key = "header-albums", span = { GridItemSpan(BASE_CELLS) }) {
            SectionHeader(if (state.albums.isEmpty()) "相册" else "相册 · ${state.albums.size}")
        }
        if (state.albums.isEmpty()) {
            item(key = "albums-empty", span = { GridItemSpan(BASE_CELLS) }) {
                EmptyState(
                    icon = GalleryIcons.AlbumsTab,
                    title = "暂无相册",
                    description = "手机里有照片或视频后，会自动按文件夹整理成相册",
                    modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                )
            }
        } else {
            itemsIndexed(
                items = state.albums,
                key = { _, album -> "album-${album.bucketId}" },
                span = { _, _ -> GridItemSpan(albumSpan) },
            ) { index, album ->
                val delay = if (index < 10) {
                    (index % albumColumns) * 30 + (index / albumColumns) * 24
                } else {
                    0
                }
                AlbumCard(
                    album = album,
                    onClick = { onOpenAlbum(album) },
                    onLongClick = { onRenameAlbum(album) },
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(durationMillis = 260, delayMillis = delay, easing = GalleryMotion.StandardEasing),
                        fadeOutSpec = tween(160),
                    ),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val palette = LocalGalleryPalette.current
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = palette.text,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(onClick = {}, onLongClick = onLongClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 4.dp, vertical = 6.dp),
    )
}

@Composable
private fun PillAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    val palette = LocalGalleryPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .pressBounce(interactionSource, pressedScale = 0.92f)
            .clip(GalleryShapes.Pill)
            .background(palette.accentSoft)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.onAccentSoft.copy(alpha = 0.2f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            tint = palette.onAccentSoft,
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = palette.onAccentSoft,
        )
    }
}

@Composable
private fun rememberThumb(id: Long, isVideo: Boolean): ImageBitmap? {
    val loader = LocalImageLoader.current
    val bitmap by produceState<ImageBitmap?>(
        initialValue = loader.peekThumb(id, isVideo)?.asImageBitmap(),
        id,
        isVideo,
    ) {
        value = loader.loadThumb(id, isVideo)?.asImageBitmap()
    }
    return bitmap
}

@Composable
private fun CoverBox(
    bitmap: ImageBitmap?,
    isVideo: Boolean,
    durationMs: Long = 0L,
    placeholderIcon: ImageVector = GalleryIcons.PhotosTab,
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
        }
        bitmap?.let {
            Image(
                bitmap = it,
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
        } ?: Icon(
            imageVector = placeholderIcon,
            contentDescription = null,
            modifier = Modifier.size(30.dp),
            tint = palette.muted.copy(alpha = 0.45f),
        )
        if (isVideo) {
            VideoBadge(
                durationMs = durationMs,
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
            )
        }
    }
}

@Composable
private fun PinnedCard(
    pinned: PinnedAlbum,
    items: List<MediaItem>,
    onClick: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val cover = items.firstOrNull()
    val bitmap = cover?.let { rememberThumb(it.id, it.isVideo) }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pressBounce(interactionSource, pressedScale = 0.95f)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.accent.copy(alpha = 0.18f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "置顶图集 ${pinned.label}，${items.size} 项"
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(3.dp)
                .shadow(
                    elevation = if (palette.isDark) 0.dp else 6.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.10f),
                    spotColor = Color.Black.copy(alpha = 0.12f),
                )
                .clip(shape),
        ) {
            CoverBox(
                bitmap = bitmap,
                isVideo = cover?.isVideo == true,
                durationMs = cover?.durationMs ?: 0L,
                placeholderIcon = pinnedIcon(pinned),
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(26.dp)
                    .background(Color(0x66000000), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = pinnedIcon(pinned),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = Color.White,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = pinned.label,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 5.dp),
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = "${items.size} 项",
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted,
            modifier = Modifier.padding(horizontal = 5.dp),
        )
    }
}

private fun pinnedIcon(pinned: PinnedAlbum): ImageVector = when (pinned) {
    PinnedAlbum.RECENT -> GalleryIcons.PhotosTab
    PinnedAlbum.CAMERA -> GalleryIcons.PhotosTab
    PinnedAlbum.VIDEOS -> GalleryIcons.Play
    PinnedAlbum.SCREENSHOTS -> GalleryIcons.Grid
    PinnedAlbum.FAVORITES -> GalleryIcons.Heart
    PinnedAlbum.LIVE -> GalleryIcons.Live
}

private fun typeIcon(group: MediaTypeGroup): ImageVector = when (group) {
    MediaTypeGroup.LIVE -> GalleryIcons.Live
    MediaTypeGroup.GIF -> GalleryIcons.Gif
    MediaTypeGroup.PANORAMA -> GalleryIcons.Panorama
}

@Composable
private fun TypeCard(
    group: MediaTypeGroup,
    items: List<MediaItem>,
    onClick: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val cover = items.firstOrNull()
    val bitmap = cover?.let { rememberThumb(it.id, it.isVideo) }
    val shape = GalleryShapes.Cover
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pressBounce(interactionSource, pressedScale = 0.96f)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.accent.copy(alpha = 0.18f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "${group.label} 图集，${items.size} 项"
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(3.dp)
                .shadow(
                    elevation = if (palette.isDark) 0.dp else 8.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.10f),
                    spotColor = Color.Black.copy(alpha = 0.12f),
                )
                .clip(shape),
        ) {
            CoverBox(
                bitmap = bitmap,
                isVideo = cover?.isVideo == true,
                durationMs = cover?.durationMs ?: 0L,
                placeholderIcon = typeIcon(group),
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .size(26.dp)
                    .background(Color(0x66000000), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = typeIcon(group),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = Color.White,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = group.label,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = "${items.size} 项",
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun MoreRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressBounce(interactionSource, pressedScale = 0.98f)
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.hairline, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.accent.copy(alpha = 0.16f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(palette.accentSoft, RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(19.dp),
                tint = palette.onAccentSoft,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                color = palette.text,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = GalleryIcons.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = palette.muted,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PinnedReorderSheet(
    order: List<PinnedAlbum>,
    onMove: (Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = GalleryShapes.Sheet,
        dragHandle = { BottomSheetDefaults.DragHandle(color = palette.muted.copy(alpha = 0.4f)) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "调整置顶顺序",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.text,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "上下移动卡片，新顺序会自动保存",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
                RoundIconButton(
                    icon = GalleryIcons.Close,
                    contentDescription = "关闭调整",
                    onClick = onDismiss,
                    background = palette.surfaceAlt,
                    bordered = false,
                )
            }
            Spacer(Modifier.height(12.dp))
            order.forEachIndexed { index, pinned ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceAlt)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.muted,
                        modifier = Modifier.width(22.dp),
                    )
                    Icon(
                        imageVector = pinnedIcon(pinned),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = palette.onAccentSoft,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = pinned.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.text,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    ReorderButton(
                        up = true,
                        enabled = index > 0,
                        onClick = { onMove(index, -1) },
                    )
                    Spacer(Modifier.width(8.dp))
                    ReorderButton(
                        up = false,
                        enabled = index < order.lastIndex,
                        onClick = { onMove(index, 1) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReorderButton(up: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val palette = LocalGalleryPalette.current
    val haptics = rememberHaptics()
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (enabled) palette.surface else palette.surfaceAlt)
            .then(
                if (enabled) {
                    Modifier
                        .border(1.dp, palette.hairline, CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClick = {
                                haptics.tick()
                                onClick()
                            },
                        )
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = GalleryIcons.ChevronRight,
            contentDescription = if (up) "上移" else "下移",
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer { rotationZ = if (up) -90f else 90f },
            tint = if (enabled) palette.text else palette.muted.copy(alpha = 0.35f),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumCard(
    album: Album,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val cover = rememberThumb(album.coverId, album.coverIsVideo)
    val shape = GalleryShapes.Cover
    Column(
        modifier = modifier
            .pressBounce(interactionSource, pressedScale = 0.96f)
            .clip(shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.accent.copy(alpha = 0.18f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
                onLongClick = {
                    haptics.longPress()
                    onLongClick()
                },
            )
            .semantics { contentDescription = "相册 ${album.name}，${album.itemCount} 项" },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
                .shadow(
                    elevation = if (palette.isDark) 0.dp else 8.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.10f),
                    spotColor = Color.Black.copy(alpha = 0.12f),
                )
                .aspectRatio(1f)
                .clip(shape)
                .background(palette.thumbPlaceholder),
            contentAlignment = Alignment.Center,
        ) {
            if (cover == null) {
                ShimmerBox(Modifier.fillMaxSize())
                Icon(
                    imageVector = GalleryIcons.PhotosTab,
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                    tint = palette.muted.copy(alpha = 0.45f),
                )
            } else {
                Image(
                    bitmap = cover,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            if (album.coverIsVideo) {
                VideoBadge(
                    durationMs = 0L,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${album.itemCount} 项",
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        Spacer(Modifier.height(4.dp))
    }
}
