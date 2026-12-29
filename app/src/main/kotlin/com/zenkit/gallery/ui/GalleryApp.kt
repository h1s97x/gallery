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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.gallery.data.MediaImageLoader
import com.zenkit.gallery.domain.AccessLevel
import com.zenkit.gallery.domain.DeleteCapability
import com.zenkit.gallery.domain.PermissionPolicy
import com.zenkit.gallery.ui.components.GalleryIcons
import com.zenkit.gallery.ui.components.LocalImageLoader
import com.zenkit.gallery.ui.components.rememberHaptics
import com.zenkit.gallery.ui.theme.GalleryMotion
import com.zenkit.gallery.ui.theme.GalleryShapes
import com.zenkit.gallery.ui.theme.GalleryTheme
import com.zenkit.gallery.ui.theme.LocalGalleryPalette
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
    var pendingDelete by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val granted = accessLevel != AccessLevel.NONE
    val partialAccess = accessLevel == AccessLevel.PARTIAL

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

    // 从系统设置返回时重新检查权限
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val now = mediaAccessLevel(context)
                if (now != accessLevel) {
                    accessLevel = now
                    if (now != AccessLevel.NONE) denied = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 获得权限或切换访问级别（全部 ↔ 部分）后重新加载数据
    LaunchedEffect(accessLevel) {
        if (accessLevel != AccessLevel.NONE) viewModel.refresh()
    }

    // 系统删除确认结果
    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val ids = pendingDelete
        pendingDelete = emptySet()
        if (result.resultCode == Activity.RESULT_OK && ids.isNotEmpty()) {
            imageLoader.evict(ids)
            viewModel.onDeleteConfirmed(ids)
            scope.launch { snackbarHostState.showSnackbar("已删除 ${ids.size} 项") }
        }
    }

    val requestDelete: (Set<Long>) -> Unit = { ids ->
        if (ids.isNotEmpty()) {
            if (!viewModel.canSystemDelete) {
                scope.launch {
                    snackbarHostState.showSnackbar(GalleryViewModel.MSG_DELETE_UNSUPPORTED)
                }
            } else {
                val items = (state.photos.items + state.albumItems.items)
                    .distinctBy { it.id }
                    .filter { it.id in ids }
                if (items.isNotEmpty()) {
                    val sender = createDeleteRequest(context, items.map { Uri.parse(it.contentUri) })
                    pendingDelete = ids
                    deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                }
            }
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
                        if (viewer == null) {
                            GalleryBottomBar(tab = state.tab, onSelect = viewModel::selectTab)
                        }
                    },
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        val albumRoute = state.albumOpen
                        if (albumRoute != null) {
                            AlbumDetailScreen(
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
                            )
                        } else {
                            // 照片 / 相册页签切换：淡入 + 微视差横移
                            AnimatedContent(
                                targetState = state.tab,
                                transitionSpec = {
                                    val forward = targetState.ordinal > initialState.ordinal
                                    (fadeIn(GalleryMotion.mediumTween()) +
                                        slideInHorizontally(GalleryMotion.mediumTween()) { if (forward) it / 10 else -it / 10 }) togetherWith
                                        (fadeOut(GalleryMotion.fastTween()) +
                                            slideOutHorizontally(GalleryMotion.fastTween()) { if (forward) -it / 12 else it / 12 })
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
                                        partialAccess = partialAccess,
                                        onManageAccess = { permissionLauncher.launch(permissions) },
                                    )
                                    GalleryTab.ALBUMS -> AlbumsScreen(
                                        state = state,
                                        onOpenAlbum = { viewModel.openAlbum(it) },
                                        onRefresh = viewModel::loadAlbums,
                                        onSort = viewModel::setAlbumSort,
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
                            onClose = viewModel::closeViewer,
                            onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                            onDelete = { item -> requestDelete(setOf(item.id)) },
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
