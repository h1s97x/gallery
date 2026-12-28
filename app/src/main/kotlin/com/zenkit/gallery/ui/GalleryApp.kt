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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.gallery.data.MediaImageLoader
import com.zenkit.gallery.domain.DeleteCapability
import com.zenkit.gallery.domain.PermissionPolicy
import com.zenkit.gallery.ui.components.GalleryIcons
import com.zenkit.gallery.ui.components.LocalImageLoader
import com.zenkit.gallery.ui.theme.GalleryTheme
import com.zenkit.gallery.ui.theme.LocalGalleryPalette
import kotlinx.coroutines.launch

/** 应用根界面：主题 + 权限闸门 + 底部导航 + 各页面 + 全屏查看器 + 系统删除确认。 */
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

    var granted by remember { mutableStateOf(hasMediaAccess(context)) }
    var denied by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val permissions = remember {
        PermissionPolicy.requested(Build.VERSION.SDK_INT).toTypedArray()
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        val now = hasMediaAccess(context)
        granted = now
        if (now) denied = false else denied = true
    }

    // 从系统设置返回时重新检查权限
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val now = hasMediaAccess(context)
                if (now != granted) {
                    granted = now
                    if (now) denied = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 获得权限后（首次进入 / 授权成功 / 从设置返回）加载数据
    LaunchedEffect(granted) {
        if (granted) viewModel.refresh()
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
        if (!granted) {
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
                        )
                        state.tab == GalleryTab.PHOTOS -> PhotosScreen(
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
                        )
                        else -> AlbumsScreen(
                            state = state,
                            onOpenAlbum = { viewModel.openAlbum(it) },
                            onRefresh = viewModel::loadAlbums,
                        )
                    }
                }
            }
            if (viewer != null) {
                val list = state.viewerItems(viewer.origin)
                if (list.isEmpty()) {
                    LaunchedEffect(viewer.itemId) { viewModel.closeViewer() }
                } else {
                    key(viewer.itemId) {
                        ViewerScreen(
                            items = list,
                            startId = viewer.itemId,
                            favorites = state.favorites,
                            onClose = viewModel::closeViewer,
                            onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                            onDelete = { item -> requestDelete(setOf(item.id)) },
                            onLoadMore = {
                                if (viewer.origin == ViewerOrigin.PHOTOS) {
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
                .padding(16.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = palette.text,
                contentColor = palette.background,
                shape = RoundedCornerShape(12.dp),
            )
        }
    }
}

@Composable
private fun GalleryBottomBar(tab: GalleryTab, onSelect: (GalleryTab) -> Unit) {
    val palette = LocalGalleryPalette.current
    NavigationBar(containerColor = palette.surface, tonalElevation = 0.dp) {
        val colors = NavigationBarItemDefaults.colors(
            selectedIconColor = palette.onAccentSoft,
            selectedTextColor = palette.text,
            indicatorColor = palette.accentSoft,
            unselectedIconColor = palette.muted,
            unselectedTextColor = palette.muted,
        )
        NavigationBarItem(
            selected = tab == GalleryTab.PHOTOS,
            onClick = { onSelect(GalleryTab.PHOTOS) },
            icon = {
                Icon(
                    imageVector = GalleryIcons.PhotosTab,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            },
            label = { Text("照片") },
            colors = colors,
        )
        NavigationBarItem(
            selected = tab == GalleryTab.ALBUMS,
            onClick = { onSelect(GalleryTab.ALBUMS) },
            icon = {
                Icon(
                    imageVector = GalleryIcons.AlbumsTab,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            },
            label = { Text("相册") },
            colors = colors,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.R)
private fun createDeleteRequest(context: Context, uris: List<Uri>): IntentSender =
    MediaStore.createDeleteRequest(context.contentResolver, uris).intentSender

/** 综合判断当前是否至少拥有「部分可读」权限（Android 14+ 允许仅选择部分照片）。 */
private fun hasMediaAccess(context: Context): Boolean {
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
    return PermissionPolicy.hasAccess(sdkInt, grantedNow)
}

private fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
