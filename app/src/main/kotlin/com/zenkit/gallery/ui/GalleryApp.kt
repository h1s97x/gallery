package com.zenkit.gallery.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.gallery.BuildConfig
import com.zenkit.gallery.data.MediaImageLoader
import com.zenkit.gallery.domain.AccessLevel
import com.zenkit.gallery.domain.PermissionPolicy
import com.zenkit.gallery.domain.PrivateEntry
import com.zenkit.gallery.domain.ShareTarget
import com.zenkit.gallery.ui.components.GalleryIcons
import com.zenkit.gallery.ui.components.LocalImageLoader
import com.zenkit.gallery.ui.components.rememberHaptics
import com.zenkit.gallery.ui.theme.GalleryMotion
import com.zenkit.gallery.ui.theme.GalleryShapes
import com.zenkit.gallery.ui.theme.GalleryTheme
import com.zenkit.gallery.ui.theme.LocalGalleryPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 应用根界面：主题 + 权限闸门 + 悬浮胶囊底栏 + 各页面 + 全屏查看器 + 系统删除确认。 */
@Composable
fun GalleryApp(viewModel: GalleryViewModel, imageLoader: MediaImageLoader) {
    GalleryTheme {
        CompositionLocalProvider(LocalImageLoader provides imageLoader) {
            GalleryContent(viewModel = viewModel, imageLoader = imageLoader)
        }
    }
}

@Composable
private fun GalleryContent(viewModel: GalleryViewModel, imageLoader: MediaImageLoader) {
    val palette = LocalGalleryPalette.current
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val photosGridState = rememberLazyGridState()
    val albumGridState = rememberLazyGridState()

    var accessLevel by remember { mutableStateOf(mediaAccessLevel(context)) }
    var denied by remember { mutableStateOf(false) }
    var moveDialogOpen by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    // 系统删除弹窗跨旋转 / 进程重建时保留待确认集合，避免确认结果丢失
    var pendingDelete by rememberSaveable { mutableStateOf(longArrayOf()) }
    var pendingDeleteEntryIds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val granted = accessLevel != AccessLevel.NONE
    val partialAccess = accessLevel == AccessLevel.PARTIAL
    val biometricAvailable = remember(context) { isBiometricAvailable(context) }

    // 系统分享选择器：返回后延迟清理私密分享临时文件，避免目标应用仍在读取时被删
    val shareChooserLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        scope.launch {
            delay(120_000L)
            viewModel.clearPrivateShareCache()
        }
    }

    fun launchShare(targets: List<ShareTarget>) {
        val chooser = buildShareChooser(context, targets)
        if (chooser == null) {
            scope.launch { snackbarHostState.showSnackbar("没有可分享的内容") }
        } else {
            shareChooserLauncher.launch(chooser)
        }
    }

    fun shareSelectedMedia() {
        val selected = viewModel.state.value.selection.selected
        val targets = viewModel.state.value.selectableItems
            .filter { it.id in selected }
            .map { ShareTarget(it.contentUri, it.mimeType) }
        launchShare(targets)
    }

    fun sharePrivateEntries(entries: List<PrivateEntry>) {
        if (entries.isEmpty()) return
        scope.launch {
            val targets = entries.mapNotNull { entry ->
                viewModel.exportPrivateForShare(entry)?.let { file ->
                    runCatching {
                        val uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
                        ShareTarget(uri.toString(), entry.mimeType)
                    }.getOrNull()
                }
            }
            if (targets.isEmpty()) {
                snackbarHostState.showSnackbar("分享准备失败，请重试")
            } else {
                launchShare(targets)
            }
        }
    }

    val permissions = remember {
        PermissionPolicy.requested(Build.VERSION.SDK_INT).toTypedArray()
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        val now = mediaAccessLevel(context)
        accessLevel = now
        if (now != AccessLevel.NONE) denied = false else denied = true
    }

    // 从系统设置返回时重新检查权限；退到后台时自动锁定私密图集
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val now = mediaAccessLevel(context)
                if (now != accessLevel) {
                    accessLevel = now
                    if (now != AccessLevel.NONE) denied = false
                }
            } else if (event == Lifecycle.Event.ON_STOP) {
                viewModel.onAppBackgrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 私密图集页面（含私密查看器）禁止截屏与最近任务预览
    DisposableEffect(state.extraScreen, context) {
        val window = (context as? Activity)?.window
        val secure = state.extraScreen == ExtraScreen.PRIVATE
        if (window != null) {
            if (secure) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        onDispose {
            if (secure) window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    // 获得权限或切换访问级别（全部 ↔ 部分）后重新加载数据
    LaunchedEffect(accessLevel) {
        if (accessLevel != AccessLevel.NONE) viewModel.refresh()
    }

    // 相册重命名 / 移动：系统写入授权弹窗返回结果
    val writeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        viewModel.onWriteConsentResult(result.resultCode == Activity.RESULT_OK)
    }
    LaunchedEffect(state.pendingWriteConsent) {
        val consent = state.pendingWriteConsent ?: return@LaunchedEffect
        viewModel.clearWriteConsent()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            viewModel.onWriteConsentResult(false)
            return@LaunchedEffect
        }
        val sender = runCatching {
            createWriteRequest(context, consent.uris.map(Uri::parse))
        }.getOrNull()
        if (sender == null) {
            viewModel.onWriteConsentResult(false)
            return@LaunchedEffect
        }
        runCatching {
            writeLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }.onFailure {
            viewModel.onWriteConsentResult(false)
        }
    }

    // 系统删除确认结果
    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val ids = pendingDelete.toSet()
        val entryIds = pendingDeleteEntryIds.toList()
        pendingDelete = longArrayOf()
        pendingDeleteEntryIds = arrayListOf()
        if (result.resultCode == Activity.RESULT_OK && ids.isNotEmpty()) {
            imageLoader.evict(ids)
            viewModel.onDeleteConfirmed(ids)
            scope.launch { snackbarHostState.showSnackbar("已删除 ${ids.size} 项") }
        } else if (entryIds.isNotEmpty()) {
            // 用户取消系统删除弹窗：丢弃刚写入最近删除的副本，避免「还在却进了回收站」
            scope.launch { viewModel.discardTrashSnapshot(entryIds) }
        }
    }

    fun requestDelete(ids: Set<Long>, toTrash: Boolean = true) {
        if (ids.isEmpty()) return
        if (!viewModel.canSystemDelete) {
            scope.launch {
                snackbarHostState.showSnackbar(GalleryViewModel.MSG_DELETE_UNSUPPORTED)
            }
            return
        }
        scope.launch {
            val entryIds = if (toTrash) viewModel.snapshotForTrash(ids) else emptyList()
            val items = viewModel.itemsForDelete(ids)
            if (items.isEmpty()) {
                if (entryIds.isNotEmpty()) viewModel.discardTrashSnapshot(entryIds)
                return@launch
            }
            val sender = createDeleteRequest(context, items.map { Uri.parse(it.contentUri) })
            pendingDelete = ids.toLongArray()
            pendingDeleteEntryIds = ArrayList(entryIds)
            deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }
    }

    // 私密图集：先加密复制进应用私有目录，再请求系统删除原始文件（不写入最近删除）
    fun confirmPrivateAdd() {
        val selected = viewModel.state.value.selection.selected
        if (selected.isEmpty()) return
        scope.launch {
            val added = viewModel.addToPrivate(selected)
            if (added.isEmpty()) {
                snackbarHostState.showSnackbar("加入私密图集失败，请检查存储空间后重试")
                return@launch
            }
            if (!viewModel.canSystemDelete) {
                snackbarHostState.showSnackbar("已加密保存到私密图集；当前系统版本无法自动移除原文件，请前往系统相册删除")
                return@launch
            }
            val items = viewModel.itemsForDelete(added)
            if (items.isEmpty()) return@launch
            pendingDelete = added.toLongArray()
            pendingDeleteEntryIds = arrayListOf()
            val sender = createDeleteRequest(context, items.map { Uri.parse(it.contentUri) })
            deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }
    }

    // 操作失败等提示统一走 Snackbar
    LaunchedEffect(state.error) {
        val message = state.error
        if (message != null) {
            viewModel.consumeError()
            snackbarHostState.showSnackbar(message)
        }
    }
    LaunchedEffect(state.message) {
        val message = state.message
        if (message != null) {
            viewModel.consumeMessage()
            snackbarHostState.showSnackbar(message)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(palette.background)) {
        // 权限页与主界面之间淡入淡出
        Crossfade(
            targetState = granted,
            animationSpec = GalleryMotion.mediumTween(),
            label = "grantGate",
        ) { allowed ->
            if (!allowed) {
                PermissionScreen(
                    denied = denied,
                    onRequest = { permissionLauncher.launch(permissions) },
                    onOpenSettings = { openAppSettings(context) },
                )
            } else {
                val viewer = state.viewer
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = palette.background,
                    bottomBar = {
                        if (viewer == null && state.extraScreen == null) {
                            GalleryBottomBar(tab = state.tab, onSelect = viewModel::selectTab)
                        }
                    },
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        val albumRoute = state.albumOpen
                        val extra = state.extraScreen
                        when {
                            albumRoute != null -> AlbumDetailScreen(
                                state = state,
                                route = albumRoute,
                                gridState = albumGridState,
                                onBack = viewModel::closeAlbum,
                                onLoadMore = viewModel::loadMoreAlbum,
                                onOpen = { viewModel.openViewer(ViewerOrigin.ALBUM, it.id) },
                                onLongPress = { viewModel.startSelection(it.id) },
                                onToggleSelect = { viewModel.toggleSelection(it.id) },
                                onClearSelection = viewModel::clearSelection,
                                onSelectAll = viewModel::selectAll,
                                onDeleteSelected = { requestDelete(state.selection.selected) },
                                onShareSelected = { shareSelectedMedia() },
                                onMoveSelected = { moveDialogOpen = true },
                                onRename = { renameOpen = true },
                            )
                            extra != null -> when (extra) {
                                ExtraScreen.TRASH -> TrashScreen(
                                    state = state,
                                    onClose = viewModel::closeExtra,
                                    onRestore = viewModel::restoreTrash,
                                    onDelete = viewModel::deleteTrash,
                                    onEmpty = viewModel::emptyTrash,
                                    onToggleSelect = viewModel::toggleTrashSelection,
                                    onToggleSelectAll = viewModel::toggleSelectAllTrash,
                                    onClearSelection = viewModel::clearTrashSelection,
                                )
                                ExtraScreen.CLEANUP -> CleanupScreen(
                                    state = state,
                                    onClose = viewModel::closeExtra,
                                    onTab = viewModel::setCleanupTab,
                                    onToggleSelect = { viewModel.toggleSelection(it.id) },
                                    onSelectIds = viewModel::selectIds,
                                    onClearSelection = viewModel::clearSelection,
                                    onDeleteSelected = { requestDelete(viewModel.state.value.selection.selected) },
                                )
                                ExtraScreen.LOCATIONS -> LocationsScreen(
                                    state = state,
                                    onClose = viewModel::closeExtra,
                                    onOpenAlbum = viewModel::openLocationAlbum,
                                )
                                ExtraScreen.PRIVATE -> PrivateAlbumScreen(
                                    state = state,
                                    onClose = viewModel::closeExtra,
                                    onStartPick = viewModel::startPrivatePick,
                                    onCancelPick = viewModel::cancelPrivatePick,
                                    onToggleSelect = { viewModel.toggleSelection(it.id) },
                                    onSelectIds = viewModel::selectIds,
                                    onClearSelection = viewModel::clearSelection,
                                    onConfirmAdd = { confirmPrivateAdd() },
                                    onRemove = viewModel::removePrivateEntries,
                                    onRestore = viewModel::restorePrivateEntries,
                                    onToggleEntrySelect = viewModel::togglePrivateSelection,
                                    onToggleSelectAll = viewModel::toggleSelectAllPrivate,
                                    onClearEntrySelection = viewModel::clearPrivateSelection,
                                    onRestoreSelected = viewModel::restoreSelectedPrivate,
                                    onShareEntries = { entries -> sharePrivateEntries(entries) },
                                    onReadBytes = viewModel::readPrivateBytes,
                                    onExportPlayback = viewModel::exportPrivateForPlayback,
                                    onSetupPin = viewModel::setupVaultPin,
                                    onUnlock = viewModel::unlockVault,
                                    onBiometricUnlock = {
                                        showBiometricPrompt(context) { viewModel.unlockVaultWithBiometric() }
                                    },
                                    biometricAvailable = biometricAvailable,
                                    onLock = viewModel::lockVault,
                                    onSetHiddenEntry = viewModel::setVaultHiddenEntry,
                                )
                            }
                            else -> {
                                // 照片 / 相册页签切换：淡入 + 微视差横移
                                AnimatedContent(
                                    targetState = state.tab,
                                    transitionSpec = {
                                        val forward = targetState.ordinal > initialState.ordinal
                                        (
                                            fadeIn(GalleryMotion.mediumTween()) +
                                                slideInHorizontally(GalleryMotion.mediumTween()) { if (forward) it / 10 else -it / 10 }
                                            ) togetherWith
                                            (
                                                fadeOut(GalleryMotion.fastTween()) +
                                                    slideOutHorizontally(GalleryMotion.fastTween()) { if (forward) -it / 12 else it / 12 }
                                                )
                                    },
                                    label = "tabContent",
                                ) { tab ->
                                    when (tab) {
                                        GalleryTab.PHOTOS -> PhotosScreen(
                                            state = state,
                                            gridState = photosGridState,
                                            onFilter = viewModel::selectFilter,
                                            onRefresh = viewModel::refresh,
                                            onColumns = viewModel::setColumns,
                                            onLoadMore = viewModel::loadMorePhotos,
                                            onOpen = { viewModel.openViewer(ViewerOrigin.PHOTOS, it.id) },
                                            onLongPress = { viewModel.startSelection(it.id) },
                                            onToggleSelect = { viewModel.toggleSelection(it.id) },
                                            onClearSelection = viewModel::clearSelection,
                                            onSelectAll = viewModel::selectAll,
                                            onDeleteSelected = { requestDelete(state.selection.selected) },
                                            onShareSelected = { shareSelectedMedia() },
                                            onMoveSelected = { moveDialogOpen = true },
                                            onCycleScale = viewModel::cycleTimelineScale,
                                            onZoomIn = viewModel::zoomInTimeline,
                                            onZoomOut = viewModel::zoomOutTimeline,
                                            onSetScale = viewModel::setTimelineScale,
                                            onToggleImmersive = viewModel::toggleImmersive,
                                            onToggleDateHeaders = viewModel::toggleDateHeaders,
                                            onEnterSelection = viewModel::enterSelection,
                                            onSearchQuery = viewModel::setSearchQuery,
                                            onClearSearch = viewModel::clearSearch,
                                            onOpenBucket = { name, items -> viewModel.openVirtualAlbum(name, items) },
                                            partialAccess = partialAccess,
                                            onManageAccess = { permissionLauncher.launch(permissions) },
                                        )
                                        GalleryTab.ALBUMS -> AlbumsScreen(
                                            state = state,
                                            onOpenAlbum = { viewModel.openAlbum(it) },
                                            onOpenVirtualAlbum = { name, items -> viewModel.openVirtualAlbum(name, items) },
                                            onMovePinned = viewModel::movePinned,
                                            onOpenExtra = viewModel::openExtra,
                                            onRefresh = viewModel::loadAlbums,
                                            onSort = viewModel::setAlbumSort,
                                            onCreateAlbum = viewModel::createAlbum,
                                            onRenameAlbum = viewModel::renameAlbum,
                                            partialAccess = partialAccess,
                                            onManageAccess = { permissionLauncher.launch(permissions) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 全屏查看器浮层：淡入放大进场，退出时保留最后内容淡出缩小
        val viewer = state.viewer
        var lastViewer by remember { mutableStateOf<ViewerRoute?>(null) }
        LaunchedEffect(viewer) {
            if (viewer != null) lastViewer = viewer
        }
        AnimatedVisibility(
            visible = viewer != null,
            enter = fadeIn(tween(220)) + scaleIn(
                initialScale = 0.94f,
                animationSpec = tween(280, easing = GalleryMotion.StandardEasing),
            ),
            exit = fadeOut(tween(180)) + scaleOut(
                targetScale = 0.94f,
                animationSpec = tween(200, easing = GalleryMotion.StandardEasing),
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            val shown = viewer ?: lastViewer
            if (shown != null) {
                val list = state.viewerItems(shown.origin)
                if (list.isEmpty()) {
                    LaunchedEffect(shown.itemId) { viewModel.closeViewer() }
                } else {
                    key(shown.itemId) {
                        ViewerScreen(
                            items = list,
                            startId = shown.itemId,
                            favorites = state.favorites,
                            scale = state.timelineScale,
                            onScaleChange = viewModel::setTimelineScale,
                            onClose = viewModel::closeViewer,
                            onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                            onDelete = { item -> requestDelete(setOf(item.id)) },
                            onShare = { item -> launchShare(listOf(ShareTarget(item.contentUri, item.mimeType))) },
                            onLoadMore = {
                                if (shown.origin == ViewerOrigin.PHOTOS) {
                                    viewModel.loadMorePhotos()
                                } else {
                                    viewModel.loadMoreAlbum()
                                }
                            },
                        )
                    }
                }
            }
        }

        if (moveDialogOpen) {
            AlbumNameDialog(
                title = "移动到相册",
                confirmLabel = "移动",
                suggestions = state.albums.filter { it.bucketId >= 0 }.map { it.name }.distinct(),
                onConfirm = { name ->
                    moveDialogOpen = false
                    viewModel.moveSelectedToAlbum(name)
                },
                onDismiss = { moveDialogOpen = false },
            )
        }
        if (renameOpen) {
            val route = state.albumOpen
            if (route != null) {
                AlbumNameDialog(
                    title = "重命名相册",
                    confirmLabel = "保存",
                    initialName = state.albums.firstOrNull { it.bucketId == route.bucketId }?.rawName?.ifBlank { route.name } ?: route.name,
                    onConfirm = { name ->
                        renameOpen = false
                        viewModel.renameAlbum(route.bucketId, name)
                    },
                    onDismiss = { renameOpen = false },
                    isDuplicate = { name ->
                        state.albums.any {
                            it.bucketId != route.bucketId &&
                                (it.name.equals(name, ignoreCase = true) || it.rawName.equals(name, ignoreCase = true))
                        }
                    },
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 86.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = palette.text,
                contentColor = palette.background,
                shape = GalleryShapes.Pill,
            )
        }
    }
}

/** 悬浮胶囊底栏：居中圆角胶囊 + 选中态浅橙底 + 按压回弹。 */
@Composable
private fun GalleryBottomBar(tab: GalleryTab, onSelect: (GalleryTab) -> Unit) {
    val palette = LocalGalleryPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(top = 4.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .shadow(
                    elevation = 16.dp,
                    shape = GalleryShapes.Pill,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.12f),
                    spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.6f else 0.14f),
                )
                .clip(GalleryShapes.Pill)
                .background(palette.surface)
                .border(1.dp, palette.hairline, GalleryShapes.Pill)
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomBarItem(
                selected = tab == GalleryTab.PHOTOS,
                icon = GalleryIcons.PhotosTab,
                label = "照片",
                onClick = { onSelect(GalleryTab.PHOTOS) },
            )
            BottomBarItem(
                selected = tab == GalleryTab.ALBUMS,
                icon = GalleryIcons.AlbumsTab,
                label = "相册",
                onClick = { onSelect(GalleryTab.ALBUMS) },
            )
        }
    }
}

@Composable
private fun BottomBarItem(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val container by animateColorAsState(
        targetValue = if (selected) palette.accentSoft else Color.Transparent,
        animationSpec = GalleryMotion.mediumTween(),
        label = "navContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) palette.onAccentSoft else palette.muted,
        animationSpec = GalleryMotion.mediumTween(),
        label = "navContent",
    )
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = GalleryMotion.PressSpring,
        label = "navPress",
    )
    Row(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(GalleryShapes.Pill)
            .background(container)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.accent.copy(alpha = 0.18f)),
                role = Role.Tab,
                onClick = {
                    if (!selected) haptics.tick()
                    onClick()
                },
            )
            .semantics { this.selected = selected }
            .padding(horizontal = 24.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = content,
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = content,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.R)
private fun createDeleteRequest(context: Context, uris: List<Uri>): IntentSender =
    MediaStore.createDeleteRequest(context.contentResolver, uris).intentSender

@RequiresApi(Build.VERSION_CODES.R)
private fun createWriteRequest(context: Context, uris: List<Uri>): IntentSender =
    MediaStore.createWriteRequest(context.contentResolver, uris).intentSender

/** 综合判断当前媒体读取权限级别（无权限 / Android 14+ 仅所选照片的部分访问 / 完整访问）。 */
private fun mediaAccessLevel(context: Context): AccessLevel {
    val sdkInt = Build.VERSION.SDK_INT
    val candidates = PermissionPolicy.requested(sdkInt).toSet() + setOf(
        PermissionPolicy.READ_MEDIA_IMAGES,
        PermissionPolicy.READ_MEDIA_VIDEO,
        PermissionPolicy.READ_MEDIA_VISUAL_USER_SELECTED,
        PermissionPolicy.READ_EXTERNAL_STORAGE,
    )
    val grantedNow = candidates.filter { permission ->
        runCatching {
            context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }.toSet()
    return PermissionPolicy.accessLevel(sdkInt, grantedNow)
}

private fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun isBiometricAvailable(context: Context): Boolean = runCatching {
    BiometricManager.from(context)
        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
}.getOrDefault(false)

private fun showBiometricPrompt(context: Context, onSuccess: () -> Unit) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
    val activity = context as? FragmentActivity ?: return
    runCatching {
        val prompt = BiometricPrompt(
            activity,
            activity.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("解锁私密图集")
            .setNegativeButtonText("使用密码")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .build()
        prompt.authenticate(info)
    }
}
