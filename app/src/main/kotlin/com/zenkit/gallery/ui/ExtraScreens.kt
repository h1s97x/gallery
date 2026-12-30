package com.zenkit.gallery.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.gallery.domain.CleanupTab
import com.zenkit.gallery.domain.DuplicateGroup
import com.zenkit.gallery.domain.LocationAlbum
import com.zenkit.gallery.domain.MediaFormatter
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.SimilarGroup
import com.zenkit.gallery.domain.TrashEntry
import com.zenkit.gallery.domain.TrashPolicy
import com.zenkit.gallery.ui.components.EmptyState
import com.zenkit.gallery.ui.components.FilterPill
import com.zenkit.gallery.ui.components.GalleryIcons
import com.zenkit.gallery.ui.components.LoadingBlock
import com.zenkit.gallery.ui.components.LocalImageLoader
import com.zenkit.gallery.ui.components.RoundIconButton
import com.zenkit.gallery.ui.components.SelectionMark
import com.zenkit.gallery.ui.components.VideoBadge
import com.zenkit.gallery.ui.components.pressBounce
import com.zenkit.gallery.ui.components.rememberHaptics
import com.zenkit.gallery.ui.theme.GalleryShapes
import com.zenkit.gallery.ui.theme.LocalGalleryPalette
import androidx.compose.foundation.lazy.grid.items as gridItems

// ---------- 通用小组件 ----------

@Composable
internal fun ExtraTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    action: (@Composable () -> Unit)? = null,
) {
    val palette = LocalGalleryPalette.current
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
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (action != null) action()
    }
}

@Composable
internal fun PillButton(
    text: String,
    onClick: () -> Unit,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .pressBounce(interactionSource, pressedScale = 0.92f, enabled = enabled)
            .clip(GalleryShapes.Pill)
            .background(if (enabled) container else container.copy(alpha = 0.4f))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = content.copy(alpha = 0.2f)),
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = if (enabled) content else content.copy(alpha = 0.5f),
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) content else content.copy(alpha = 0.5f),
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
internal fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    danger: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceHigh,
        titleContentColor = palette.text,
        textContentColor = palette.muted,
        shape = RoundedCornerShape(24.dp),
        title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(text = text, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmLabel,
                    color = if (danger) palette.danger else palette.accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "取消", color = palette.muted)
            }
        },
    )
}

// ---------- 最近删除 ----------

@Composable
fun TrashScreen(
    state: GalleryUiState,
    onClose: () -> Unit,
    onRestore: (Set<String>) -> Unit,
    onDelete: (Set<String>) -> Unit,
    onEmpty: () -> Unit,
    onToggleSelect: (String) -> Unit,
    onToggleSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    var selecting by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<TrashEntry?>(null) }
    var pendingBatchDelete by remember { mutableStateOf(false) }
    var pendingEmpty by remember { mutableStateOf(false) }
    val selectedEntries = state.trash.filter { it.id in state.trashSelectedIds }
    val selectedIds = selectedEntries.map { it.id }.toSet()
    val allSelected = state.trash.isNotEmpty() && state.trash.all { it.id in state.trashSelectedIds }
    fun exitSelection() {
        selecting = false
        onClearSelection()
    }
    BackHandler {
        if (selecting) exitSelection() else onClose()
    }
    Column(modifier = modifier.fillMaxSize().background(palette.background)) {
        ExtraTopBar(
            title = if (selecting) "选择最近删除" else "最近删除",
            subtitle = when {
                selecting -> "已选 ${selectedEntries.size} 项"
                state.trash.isEmpty() -> "删除后保留 30 天"
                else -> "${state.trash.size} 项 · 删除后保留 30 天"
            },
            onBack = { if (selecting) exitSelection() else onClose() },
            action = {
                if (selecting) {
                    PillButton(
                        text = "完成",
                        onClick = { exitSelection() },
                        container = palette.accentSoft,
                        content = palette.onAccentSoft,
                    )
                } else if (state.trash.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PillButton(
                            text = "选择",
                            onClick = { selecting = true },
                            container = palette.accentSoft,
                            content = palette.onAccentSoft,
                        )
                        Spacer(Modifier.width(8.dp))
                        PillButton(
                            text = "清空",
                            onClick = { pendingEmpty = true },
                            container = palette.dangerSoft,
                            content = palette.danger,
                        )
                    }
                }
            },
        )
        if (selecting) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PillButton(
                    text = if (allSelected) "取消全选" else "全选",
                    onClick = onToggleSelectAll,
                    container = palette.accentSoft,
                    content = palette.onAccentSoft,
                )
                Spacer(Modifier.weight(1f))
                PillButton(
                    text = "恢复 ${selectedEntries.size}",
                    onClick = {
                        onRestore(selectedIds)
                        exitSelection()
                    },
                    container = palette.accent,
                    content = palette.onAccent,
                    enabled = selectedEntries.isNotEmpty(),
                )
                Spacer(Modifier.width(8.dp))
                PillButton(
                    text = "删除 ${selectedEntries.size}",
                    onClick = { pendingBatchDelete = true },
                    container = palette.danger,
                    content = Color.White,
                    enabled = selectedEntries.isNotEmpty(),
                    icon = GalleryIcons.Trash,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            when {
                !state.trashLoaded && state.trashLoading -> LoadingBlock("正在读取最近删除…")
                state.trash.isEmpty() -> EmptyState(
                    icon = GalleryIcons.History,
                    title = "最近删除是空的",
                    description = "在相册里删除的照片和视频，会在这里保留 30 天，期间可以恢复",
                    modifier = Modifier.padding(bottom = 60.dp),
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.trash, key = { it.id }) { entry ->
                        TrashRow(
                            entry = entry,
                            selecting = selecting,
                            selected = entry.id in state.trashSelectedIds,
                            onToggleSelect = { onToggleSelect(entry.id) },
                            onRestore = { onRestore(setOf(entry.id)) },
                            onDelete = { pendingDelete = entry },
                        )
                    }
                }
            }
        }
    }
    pendingDelete?.let { entry ->
        ConfirmDialog(
            title = "永久删除",
            text = "「${entry.displayName.ifBlank { "未命名" }}」将从最近删除中永久移除，无法恢复。",
            confirmLabel = "永久删除",
            danger = true,
            onConfirm = {
                onDelete(setOf(entry.id))
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
    if (pendingBatchDelete) {
        ConfirmDialog(
            title = "永久删除所选",
            text = "将永久删除所选的 ${selectedEntries.size} 项，无法恢复。",
            confirmLabel = "永久删除",
            danger = true,
            onConfirm = {
                onDelete(selectedIds)
                pendingBatchDelete = false
                exitSelection()
            },
            onDismiss = { pendingBatchDelete = false },
        )
    }
    if (pendingEmpty) {
        ConfirmDialog(
            title = "清空最近删除",
            text = "将永久删除最近删除中的 ${state.trash.size} 项，无法恢复。",
            confirmLabel = "清空",
            danger = true,
            onConfirm = {
                onEmpty()
                pendingEmpty = false
                exitSelection()
            },
            onDismiss = { pendingEmpty = false },
        )
    }
}

@Composable
private fun TrashRow(
    entry: TrashEntry,
    selecting: Boolean,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
    val shape = RoundedCornerShape(18.dp)
    val days = TrashPolicy.remainingDays(entry.deletedAtSec, System.currentTimeMillis() / 1000L)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, if (selected) palette.accent else palette.hairline, shape)
            .clickable(enabled = selecting, onClick = onToggleSelect)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selecting) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (selected) palette.accent else palette.surfaceAlt)
                    .border(1.5.dp, if (selected) palette.accent else palette.hairline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = GalleryIcons.Check,
                        contentDescription = "已选中",
                        modifier = Modifier.size(15.dp),
                        tint = palette.onAccent,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
        }
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surfaceAlt),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (entry.isVideo) GalleryIcons.Play else GalleryIcons.PhotosTab,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = palette.muted,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.displayName.ifBlank { "未命名" },
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${MediaFormatter.formatSize(entry.sizeBytes)} · 剩余 $days 天 · 删除于 ${MediaFormatter.formatDateTime(entry.deletedAtSec)}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!selecting) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(
                        text = "恢复",
                        onClick = onRestore,
                        container = palette.accentSoft,
                        content = palette.onAccentSoft,
                        icon = GalleryIcons.History,
                    )
                    PillButton(
                        text = "删除",
                        onClick = onDelete,
                        container = palette.dangerSoft,
                        content = palette.danger,
                        icon = GalleryIcons.Trash,
                    )
                }
            }
        }
    }
}

// ---------- 清理建议 ----------

@Composable
fun CleanupScreen(
    state: GalleryUiState,
    onClose: () -> Unit,
    onTab: (CleanupTab) -> Unit,
    onToggleSelect: (MediaItem) -> Unit,
    onSelectIds: (Collection<Long>) -> Unit,
    onClearSelection: () -> Unit,
    onDeleteSelected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    BackHandler(onBack = onClose)
    val cleanup = state.cleanup
    val loadingFirst = state.cleanupLoading && !state.cleanupLoaded
    val tabItems: List<MediaItem> = when (state.cleanupTab) {
        CleanupTab.BIG_FILES -> cleanup.bigFiles
        CleanupTab.DUPLICATES -> cleanup.duplicateRemovable + cleanup.similarRemovable
        CleanupTab.SCREENSHOTS -> cleanup.screenshots
    }
    val selectableIds = tabItems.map { it.id }
    val selectedCount = state.selection.selected.count { it in selectableIds }
    val allSelected = selectableIds.isNotEmpty() && selectedCount == selectableIds.size
    val subtitle = when {
        loadingFirst -> "正在分析…"
        !state.cleanupLoaded -> "大文件、重复项、相似照片与截图"
        else -> {
            val count = cleanup.bigFiles.size + cleanup.duplicateRemovable.size +
                cleanup.similarRemovable.size + cleanup.screenshots.size
            if (count == 0) "没有发现可清理的内容" else "共 $count 项可清理"
        }
    }
    Column(modifier = modifier.fillMaxSize().background(palette.background)) {
        ExtraTopBar(title = "清理建议", subtitle = subtitle, onBack = onClose)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CleanupTab.entries.forEach { tab ->
                FilterPill(
                    text = "${tab.label} ${tabCount(cleanup, tab)}",
                    selected = state.cleanupTab == tab,
                    onClick = { onTab(tab) },
                )
            }
        }
        if (selectableIds.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PillButton(
                    text = if (allSelected) "取消全选" else "全选",
                    onClick = {
                        if (allSelected) onClearSelection() else onSelectIds(selectableIds)
                    },
                    container = palette.accentSoft,
                    content = palette.onAccentSoft,
                )
                Spacer(Modifier.weight(1f))
                PillButton(
                    text = "删除所选 $selectedCount 项",
                    onClick = onDeleteSelected,
                    container = palette.danger,
                    content = Color.White,
                    enabled = selectedCount > 0,
                    icon = GalleryIcons.Trash,
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            when {
                loadingFirst -> LoadingBlock("正在读取指纹并分析重复项与相似照片…")
                state.cleanupTab == CleanupTab.BIG_FILES -> {
                    if (cleanup.bigFiles.isEmpty()) {
                        EmptyState(
                            icon = GalleryIcons.Clean,
                            title = "没有大文件",
                            description = "超过 ${MediaFormatter.formatSize(com.zenkit.gallery.domain.CleanupAdvisor.BIG_FILE_BYTES)} 的照片和视频会显示在这里",
                            modifier = Modifier.padding(bottom = 60.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(cleanup.bigFiles, key = { it.id }) { item ->
                                CleanupMediaRow(
                                    item = item,
                                    selected = state.selection.isSelected(item.id),
                                    onClick = { onToggleSelect(item) },
                                )
                            }
                        }
                    }
                }
                state.cleanupTab == CleanupTab.DUPLICATES -> {
                    if (cleanup.duplicateGroups.isEmpty() && cleanup.similarGroups.isEmpty()) {
                        EmptyState(
                            icon = GalleryIcons.Clean,
                            title = "没有重复项",
                            description = "内容完全相同的文件会归为一组并保留最新的一项；画面相似的照片会归为一组并保留分辨率最高的一项",
                            modifier = Modifier.padding(bottom = 60.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            cleanup.duplicateGroups.forEach { group ->
                                item(key = "group-${group.signature}") {
                                    DuplicateHeader(group)
                                }
                                items(group.items, key = { "dup-${group.signature}-${it.id}" }) { item ->
                                    val keep = item.id == group.items.first().id
                                    CleanupMediaRow(
                                        item = item,
                                        selected = !keep && state.selection.isSelected(item.id),
                                        keepLabel = keep,
                                        onClick = { if (!keep) onToggleSelect(item) },
                                    )
                                }
                            }
                            cleanup.similarGroups.forEach { group ->
                                item(key = "similar-${group.items.first().id}") {
                                    SimilarHeader(group)
                                }
                                items(group.items, key = { "sim-${group.items.first().id}-${it.id}" }) { item ->
                                    val keep = item.id == group.items.first().id
                                    CleanupMediaRow(
                                        item = item,
                                        selected = !keep && state.selection.isSelected(item.id),
                                        keepLabel = keep,
                                        onClick = { if (!keep) onToggleSelect(item) },
                                    )
                                }
                            }
                        }
                    }
                }
                else -> {
                    if (cleanup.screenshots.isEmpty()) {
                        EmptyState(
                            icon = GalleryIcons.Clean,
                            title = "没有截图或录屏",
                            description = "目录或文件名包含 Screenshot / 截屏 / 录屏 的媒体会显示在这里",
                            modifier = Modifier.padding(bottom = 60.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(cleanup.screenshots, key = { it.id }) { item ->
                                CleanupMediaRow(
                                    item = item,
                                    selected = state.selection.isSelected(item.id),
                                    onClick = { onToggleSelect(item) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun tabCount(cleanup: com.zenkit.gallery.domain.CleanupSuggestions, tab: CleanupTab): Int =
    when (tab) {
        CleanupTab.BIG_FILES -> cleanup.bigFiles.size
        CleanupTab.DUPLICATES -> cleanup.duplicateRemovable.size + cleanup.similarRemovable.size
        CleanupTab.SCREENSHOTS -> cleanup.screenshots.size
    }

@Composable
private fun DuplicateHeader(group: DuplicateGroup) {
    val palette = LocalGalleryPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "重复组 · ${group.items.size} 项",
            style = MaterialTheme.typography.titleSmall,
            color = palette.text,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "可释放 ${MediaFormatter.formatSize(group.reclaimableBytes)}",
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted,
        )
    }
}

@Composable
private fun SimilarHeader(group: SimilarGroup) {
    val palette = LocalGalleryPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "相似照片 · ${group.items.size} 项",
            style = MaterialTheme.typography.titleSmall,
            color = palette.text,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "保留分辨率最高 · 可释放 ${MediaFormatter.formatSize(group.reclaimableBytes)}",
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted,
        )
    }
}

@Composable
private fun CleanupMediaRow(
    item: MediaItem,
    selected: Boolean,
    onClick: () -> Unit,
    keepLabel: Boolean = false,
) {
    val palette = LocalGalleryPalette.current
    val loader = LocalImageLoader.current
    val haptics = rememberHaptics()
    val shape = RoundedCornerShape(16.dp)
    val thumb by produceState<ImageBitmap?>(
        initialValue = loader.peekThumb(item.id, item.isVideo)?.asImageBitmap(),
        item.id,
        item.isVideo,
    ) {
        value = loader.loadThumb(item.id, item.isVideo)?.asImageBitmap()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) palette.accentSoft.copy(alpha = 0.6f) else palette.surface)
            .border(1.dp, if (selected) palette.accent.copy(alpha = 0.5f) else palette.hairline, shape)
            .clickable(
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "${item.displayName}，${MediaFormatter.formatSize(item.sizeBytes)}"
            }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(palette.thumbPlaceholder),
            contentAlignment = Alignment.Center,
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb!!,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(
                    imageVector = if (item.isVideo) GalleryIcons.Play else GalleryIcons.PhotosTab,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = palette.muted.copy(alpha = 0.55f),
                )
            }
            if (item.isVideo) {
                VideoBadge(
                    durationMs = item.durationMs,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.displayName.ifBlank { "未命名" },
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${MediaFormatter.formatSize(item.sizeBytes)} · ${MediaFormatter.formatDateTime(item.timelineSec)}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (keepLabel) {
            Box(
                modifier = Modifier
                    .clip(GalleryShapes.Pill)
                    .background(palette.accentSoft)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "保留",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.onAccentSoft,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        } else {
            SelectionMark(selected = selected)
        }
    }
}

// ---------- 地点 ----------

@Composable
fun LocationsScreen(
    state: GalleryUiState,
    onClose: () -> Unit,
    onOpenAlbum: (LocationAlbum) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    BackHandler(onBack = onClose)
    val loadingFirst = state.locationsLoading && !state.locationsLoaded
    val subtitle = when {
        loadingFirst -> "正在读取位置信息…"
        !state.locationsLoaded -> "按拍摄地点自动分组"
        state.locationAlbums.isEmpty() -> "没有带位置信息的照片"
        else -> "${state.locationAlbums.size} 个地点"
    }
    Column(modifier = modifier.fillMaxSize().background(palette.background)) {
        ExtraTopBar(title = "地点", subtitle = subtitle, onBack = onClose)
        Spacer(Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            when {
                loadingFirst -> LoadingBlock("正在读取照片位置信息…")
                state.locationAlbums.isEmpty() -> EmptyState(
                    icon = GalleryIcons.Pin,
                    title = "没有带位置信息的照片",
                    description = "照片的 EXIF 中包含拍摄地点时，会在本机按地点自动整理成图集，不联网、不显示地图",
                    modifier = Modifier.padding(bottom = 60.dp),
                )
                else -> LocationGrid(albums = state.locationAlbums, onOpen = onOpenAlbum)
            }
        }
    }
}

@Composable
private fun LocationGrid(albums: List<LocationAlbum>, onOpen: (LocationAlbum) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        gridItems(albums, key = { it.key }) { album ->
            LocationCard(album = album, onClick = { onOpen(album) })
        }
    }
}

@Composable
private fun LocationCard(album: LocationAlbum, onClick: () -> Unit) {
    val palette = LocalGalleryPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val loader = LocalImageLoader.current
    val cover by produceState<ImageBitmap?>(
        initialValue = loader.peekThumb(album.coverId, album.coverIsVideo)?.asImageBitmap(),
        album.coverId,
        album.coverIsVideo,
    ) {
        value = loader.loadThumb(album.coverId, album.coverIsVideo)?.asImageBitmap()
    }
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
                contentDescription = "地点 ${album.name}，${album.itemCount} 项"
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .background(palette.thumbPlaceholder),
            contentAlignment = Alignment.Center,
        ) {
            if (cover != null) {
                Image(
                    bitmap = cover!!,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(
                    imageVector = GalleryIcons.Pin,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                    tint = palette.muted.copy(alpha = 0.45f),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .size(26.dp)
                    .background(Color(0x66000000), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = GalleryIcons.Pin,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = Color.White,
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 6.dp)) {
            Icon(
                imageVector = GalleryIcons.Pin,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = palette.muted,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = album.name,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
