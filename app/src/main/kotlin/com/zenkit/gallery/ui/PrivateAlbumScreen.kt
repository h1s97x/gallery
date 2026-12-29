package com.zenkit.gallery.ui

import android.graphics.BitmapFactory
import android.widget.VideoView
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.zenkit.gallery.domain.MediaFormatter
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.PrivateEntry
import com.zenkit.gallery.domain.ThumbnailPolicy
import com.zenkit.gallery.domain.TimelineGrouper
import com.zenkit.gallery.ui.components.EmptyState
import com.zenkit.gallery.ui.components.GalleryIcons
import com.zenkit.gallery.ui.components.LoadingBlock
import com.zenkit.gallery.ui.components.MediaGrid
import com.zenkit.gallery.ui.components.RoundIconButton
import com.zenkit.gallery.ui.components.SelectionMark
import com.zenkit.gallery.ui.components.VideoBadge
import com.zenkit.gallery.ui.components.pressBounce
import com.zenkit.gallery.ui.components.rememberHaptics
import com.zenkit.gallery.ui.theme.GalleryMotion
import com.zenkit.gallery.ui.theme.GalleryShapes
import com.zenkit.gallery.ui.theme.LocalGalleryPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val PrivateViewerBackground = Color(0xFF0A0A0B)

/**
 * 私密图集：正常模式展示加密条目网格（缩略图按需解密）+「添加」进入选择器；
 * 选择器模式复用 MediaGrid 多选，把选中媒体加密复制进应用私有目录。
 */
@Composable
fun PrivateAlbumScreen(
    state: GalleryUiState,
    onClose: () -> Unit,
    onStartPick: () -> Unit,
    onCancelPick: () -> Unit,
    onToggleSelect: (MediaItem) -> Unit,
    onSelectIds: (Collection<Long>) -> Unit,
    onClearSelection: () -> Unit,
    onConfirmAdd: () -> Unit,
    onRemove: (Set<String>) -> Unit,
    onRestore: (Set<String>) -> Unit,
    onToggleEntrySelect: (String) -> Unit,
    onToggleSelectAll: () -> Unit,
    onClearEntrySelection: () -> Unit,
    onRestoreSelected: () -> Unit,
    onReadBytes: suspend (PrivateEntry) -> ByteArray?,
    onExportPlayback: suspend (PrivateEntry) -> File?,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    var viewing by remember { mutableStateOf<PrivateEntry?>(null) }
    var pendingRemove by remember { mutableStateOf<PrivateEntry?>(null) }
    var pendingRestore by remember { mutableStateOf<List<PrivateEntry>>(emptyList()) }
    var selecting by remember { mutableStateOf(false) }
    val selectedEntries = state.privateEntries.filter { it.id in state.privateSelectedIds }
    fun exitSelection() {
        selecting = false
        onClearEntrySelection()
    }
    BackHandler {
        when {
            pendingRemove != null -> pendingRemove = null
            pendingRestore.isNotEmpty() -> pendingRestore = emptyList()
            viewing != null -> viewing = null
            selecting -> exitSelection()
            state.privatePicking -> onCancelPick()
            else -> onClose()
        }
    }
    Box(modifier = modifier.fillMaxSize().background(palette.background)) {
        if (state.privatePicking) {
            PrivatePicker(
                state = state,
                onCancelPick = onCancelPick,
                onToggleSelect = onToggleSelect,
                onSelectIds = onSelectIds,
                onClearSelection = onClearSelection,
                onConfirmAdd = onConfirmAdd,
            )
        } else {
            PrivateAlbumContent(
                state = state,
                selecting = selecting,
                selectedEntries = selectedEntries,
                onClose = onClose,
                onStartPick = {
                    selecting = false
                    onClearEntrySelection()
                    onStartPick()
                },
                onEnterSelect = { selecting = true },
                onExitSelect = { exitSelection() },
                onToggleEntrySelect = onToggleEntrySelect,
                onToggleSelectAll = onToggleSelectAll,
                onRestoreSelected = {
                    if (selectedEntries.isNotEmpty()) {
                        onRestoreSelected()
                        exitSelection()
                    }
                },
                onOpen = { viewing = it },
                onReadBytes = onReadBytes,
            )
        }
        val shown = viewing
        if (shown != null) {
            PrivateViewer(
                entry = shown,
                onReadBytes = onReadBytes,
                onExportPlayback = onExportPlayback,
                onClose = { viewing = null },
                onRemove = { pendingRemove = shown },
                onRestore = { pendingRestore = listOf(shown) },
            )
        }
    }
    if (pendingRestore.isNotEmpty()) {
        val entries = pendingRestore
        val batch = entries.size > 1
        ConfirmDialog(
            title = if (batch) "批量移出到系统相册" else "移出到系统相册",
            text = if (batch) {
                "将 ${entries.size} 项解密写回系统相册的 GalleryRestore 目录，并从私密图集中移除加密副本；重名文件会自动加序号。"
            } else {
                "「${entries.first().displayName.ifBlank { "未命名" }}」将解密写回系统相册的 GalleryRestore 目录，并从私密图集中移除加密副本。"
            },
            confirmLabel = "移出",
            danger = false,
            onConfirm = {
                onRestore(entries.map { it.id }.toSet())
                pendingRestore = emptyList()
                if (batch) exitSelection() else viewing = null
            },
            onDismiss = { pendingRestore = emptyList() },
        )
    }
    pendingRemove?.let { entry ->
        ConfirmDialog(
            title = "移除私密文件",
            text = "「${entry.displayName.ifBlank { "未命名" }}」将从私密图集中永久删除，无法恢复。",
            confirmLabel = "移除",
            danger = true,
            onConfirm = {
                onRemove(setOf(entry.id))
                pendingRemove = null
                viewing = null
            },
            onDismiss = { pendingRemove = null },
        )
    }
}

@Composable
private fun PrivateAlbumContent(
    state: GalleryUiState,
    selecting: Boolean,
    selectedEntries: List<PrivateEntry>,
    onClose: () -> Unit,
    onStartPick: () -> Unit,
    onEnterSelect: () -> Unit,
    onExitSelect: () -> Unit,
    onToggleEntrySelect: (String) -> Unit,
    onToggleSelectAll: () -> Unit,
    onRestoreSelected: () -> Unit,
    onOpen: (PrivateEntry) -> Unit,
    onReadBytes: suspend (PrivateEntry) -> ByteArray?,
) {
    val palette = LocalGalleryPalette.current
    val loadingFirst = !state.privateLoaded && state.privateLoading
    val selectedIds = state.privateSelectedIds
    val allSelected = state.privateEntries.isNotEmpty() &&
        state.privateEntries.all { it.id in selectedIds }
    val subtitle = when {
        selecting -> "已选 ${selectedEntries.size} 项"
        state.privateEntries.isEmpty() -> "加密保存在应用私有目录"
        else -> "${state.privateEntries.size} 项 · 加密保存在应用私有目录"
    }
    Column(modifier = Modifier.fillMaxSize()) {
        ExtraTopBar(
            title = if (selecting) "选择私密文件" else "私密图集",
            subtitle = subtitle,
            onBack = if (selecting) onExitSelect else onClose,
            action = {
                if (selecting) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PillButton(
                            text = if (allSelected) "取消全选" else "全选",
                            onClick = onToggleSelectAll,
                            container = palette.accentSoft,
                            content = palette.onAccentSoft,
                        )
                        Spacer(Modifier.width(8.dp))
                        PillButton(
                            text = "移出 ${selectedEntries.size}",
                            onClick = onRestoreSelected,
                            container = palette.accent,
                            content = palette.onAccent,
                            enabled = selectedEntries.isNotEmpty(),
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (state.privateEntries.isNotEmpty()) {
                            PillButton(
                                text = "选择",
                                onClick = onEnterSelect,
                                container = palette.accentSoft,
                                content = palette.onAccentSoft,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        PillButton(
                            text = "添加",
                            onClick = onStartPick,
                            container = palette.accent,
                            content = palette.onAccent,
                            icon = GalleryIcons.Lock,
                        )
                    }
                }
            },
        )
        Spacer(Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            when {
                loadingFirst -> LoadingBlock("正在解密私密图集…")
                state.privateEntries.isEmpty() -> EmptyState(
                    icon = GalleryIcons.Lock,
                    title = "私密图集是空的",
                    description = "点右上角「添加」，选择要移入私密图集并隐藏的照片或视频；文件会加密保存在应用私有目录",
                    modifier = Modifier.padding(bottom = 60.dp),
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(state.privateEntries, key = { it.id }) { entry ->
                        val selected = entry.id in selectedIds
                        PrivateTile(
                            entry = entry,
                            selected = selected,
                            selecting = selecting,
                            onReadBytes = onReadBytes,
                            onClick = {
                                if (selecting) {
                                    onToggleEntrySelect(entry.id)
                                } else {
                                    onOpen(entry)
                                }
                            },
                            onLongClick = {
                                if (!selecting) onEnterSelect()
                                if (!selected) onToggleEntrySelect(entry.id)
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PrivateTile(
    entry: PrivateEntry,
    selected: Boolean,
    selecting: Boolean,
    onReadBytes: suspend (PrivateEntry) -> ByteArray?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
    val haptics = rememberHaptics()
    val hapticState = remember { haptics }
    val bitmap by produceState<ImageBitmap?>(initialValue = null, entry.id) {
        value = withContext(Dispatchers.Default) {
            if (entry.isVideo) {
                null
            } else {
                onReadBytes(entry)?.let { bytes -> decodeSampled(bytes, 360)?.asImageBitmap() }
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.thumbPlaceholder)
            .then(
                if (selected) Modifier.border(2.dp, palette.accent, RoundedCornerShape(10.dp))
                else Modifier,
            )
            .combinedClickable(
                role = Role.Button,
                onClick = {
                    hapticState.tick()
                    onClick()
                },
                onLongClick = {
                    hapticState.longPress()
                    onLongClick()
                },
            )
            .semantics {
                contentDescription = buildString {
                    append("私密")
                    append(if (entry.isVideo) "视频" else "图片")
                    append(' ')
                    append(entry.displayName)
                    if (selecting) append(if (selected) "，已选中" else "，未选中")
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val shown = bitmap
        if (shown != null) {
            Image(
                bitmap = shown,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                imageVector = if (entry.isVideo) GalleryIcons.Play else GalleryIcons.Lock,
                contentDescription = null,
                modifier = Modifier.size(26.dp),
                tint = palette.muted.copy(alpha = 0.5f),
            )
        }
        if (entry.isVideo) {
            VideoBadge(
                durationMs = entry.durationMs,
                modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp),
            )
        }
        if (selecting) {
            if (selected) {
                Box(modifier = Modifier.fillMaxSize().background(palette.accent.copy(alpha = 0.16f)))
            }
            SelectionMark(
                selected = selected,
                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp),
            )
        }
    }
}

@Composable
private fun PrivatePicker(
    state: GalleryUiState,
    onCancelPick: () -> Unit,
    onToggleSelect: (MediaItem) -> Unit,
    onSelectIds: (Collection<Long>) -> Unit,
    onClearSelection: () -> Unit,
    onConfirmAdd: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
    val items = state.visibleAllItems
    val ids = remember(items) { items.map { it.id } }
    val selectedCount = state.selection.selected.count { it in ids }
    val allSelected = ids.isNotEmpty() && selectedCount == ids.size
    val days = remember(items) { TimelineGrouper.group(items) }
    val forcedSelection = state.selection.copy(active = true)
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(
                icon = GalleryIcons.Close,
                contentDescription = "取消添加",
                onClick = onCancelPick,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "选择照片或视频",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "已选 $selectedCount 项",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
            PillButton(
                text = if (allSelected) "取消全选" else "全选",
                onClick = {
                    if (allSelected) onClearSelection() else onSelectIds(ids)
                },
                container = palette.accentSoft,
                content = palette.onAccentSoft,
            )
            Spacer(Modifier.width(8.dp))
            PillButton(
                text = "移入 $selectedCount",
                onClick = onConfirmAdd,
                container = palette.accent,
                content = palette.onAccent,
                enabled = selectedCount > 0,
                icon = GalleryIcons.Lock,
            )
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            if (items.isEmpty()) {
                EmptyState(
                    icon = GalleryIcons.Lock,
                    title = "没有可添加的照片",
                    description = "设备上可访问的照片和视频都已经在私密图集中",
                    modifier = Modifier.padding(bottom = 60.dp),
                )
            } else {
                val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                MediaGrid(
                    days = days,
                    showHeaders = false,
                    columns = state.columns.columns,
                    favorites = emptySet(),
                    selection = forcedSelection,
                    hasMore = false,
                    loading = false,
                    gridState = gridState,
                    onLoadMore = {},
                    onClick = { onToggleSelect(it) },
                    onLongClick = { onToggleSelect(it) },
                )
            }
        }
    }
}

@Composable
private fun PrivateViewer(
    entry: PrivateEntry,
    onReadBytes: suspend (PrivateEntry) -> ByteArray?,
    onExportPlayback: suspend (PrivateEntry) -> File?,
    onClose: () -> Unit,
    onRemove: () -> Unit,
    onRestore: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
    var playing by remember(entry.id) { mutableStateOf(false) }
    var videoView by remember(entry.id) { mutableStateOf<VideoView?>(null) }
    val image by produceState<ImageBitmap?>(initialValue = null, entry.id) {
        value = withContext(Dispatchers.Default) {
            if (entry.isVideo) {
                null
            } else {
                onReadBytes(entry)?.let { bytes -> decodeSampled(bytes, 1400)?.asImageBitmap() }
            }
        }
    }
    val videoFile by produceState<File?>(initialValue = null, entry.id) {
        value = if (entry.isVideo) onExportPlayback(entry) else null
    }
    DisposableEffect(entry.id) {
        onDispose { videoView?.stopPlayback() }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PrivateViewerBackground),
        contentAlignment = Alignment.Center,
    ) {
        when {
            entry.isVideo -> {
                val file = videoFile
                if (file == null) {
                    LoadingBlock("正在解密视频…")
                } else {
                    AndroidView(
                        factory = { context ->
                            VideoView(context).apply {
                                setVideoPath(file.absolutePath)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    start()
                                    playing = true
                                }
                                videoView = this
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    val view = videoView ?: return@clickable
                                    if (view.isPlaying) {
                                        view.pause()
                                        playing = false
                                    } else {
                                        view.start()
                                        playing = true
                                    }
                                },
                            ),
                    )
                }
            }
            image != null -> Image(
                bitmap = image!!,
                contentDescription = entry.displayName,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
            else -> LoadingBlock("正在解密图片…")
        }
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Color(0xD9000000), Color(0x00000000))),
                )
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PrivateViewerButton(GalleryIcons.Back, "返回", onClose)
            Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(
                    text = entry.displayName.ifBlank { "未命名" },
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = "已加密 · ${MediaFormatter.formatSize(entry.sizeBytes)}",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 11.sp,
                )
            }
            PrivateViewerTextButton(label = "移出", contentDescription = "移出到系统相册", onClick = onRestore)
            Spacer(Modifier.width(6.dp))
            PrivateViewerButton(GalleryIcons.Lock, "移除私密文件", onRemove, tint = Color(0xFFFF8A80))
        }
    }
}

@Composable
private fun PrivateViewerTextButton(
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .height(42.dp)
            .pressBounce(interactionSource, pressedScale = 0.86f)
            .clip(CircleShape)
            .background(Color(0x40000000))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.22f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .semantics { this.contentDescription = contentDescription }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun PrivateViewerButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = Color.White,
) {
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(42.dp)
            .pressBounce(interactionSource, pressedScale = 0.86f)
            .clip(CircleShape)
            .background(Color(0x40000000))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.22f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(21.dp),
            tint = tint,
        )
    }
}

/** 采样解码私密图集字节，控制内存占用。 */
private fun decodeSampled(bytes: ByteArray, maxDim: Int) = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val sample = ThumbnailPolicy.computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim, maxDim)
        .coerceAtLeast(1)
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}.getOrNull()
