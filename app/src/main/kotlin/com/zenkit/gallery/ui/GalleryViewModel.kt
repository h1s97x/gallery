package com.zenkit.gallery.ui

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenkit.gallery.domain.Album
import com.zenkit.gallery.domain.AlbumGrouper
import com.zenkit.gallery.domain.AlbumSort
import com.zenkit.gallery.domain.DeleteCapability
import com.zenkit.gallery.domain.GalleryPreferences
import com.zenkit.gallery.domain.GridColumns
import com.zenkit.gallery.domain.LauncherShortcut
import com.zenkit.gallery.domain.MediaFilter
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.MediaQuery
import com.zenkit.gallery.domain.MediaRepository
import com.zenkit.gallery.domain.PagedItems
import com.zenkit.gallery.domain.SelectionState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 相册主 ViewModel：持有时间线（分页）、相册、收藏、多选、查看器路由的全部状态。
 * 构造参数可注入 sdkInt / IO 调度器 / 外部协程作用域，便于 JVM 单测同步驱动。
 */
class GalleryViewModel(
    private val repository: MediaRepository,
    private val preferences: GalleryPreferences,
    private val sdkInt: Int = Build.VERSION.SDK_INT,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    scope: CoroutineScope? = null,
) : ViewModel() {

    private val workScope: CoroutineScope = scope ?: viewModelScope

    private val _state = MutableStateFlow(
        GalleryUiState(
            favorites = repository.favorites.value,
            columns = GridColumns.fromColumns(preferences.loadColumns()),
            albumSort = preferences.loadAlbumSort(),
        ),
    )
    val state: StateFlow<GalleryUiState> = _state.asStateFlow()

    val canSystemDelete: Boolean get() = DeleteCapability.supportsSystemDelete(sdkInt)

    private var photosJob: Job? = null
    private var albumJob: Job? = null
    private var albumsJob: Job? = null

    init {
        workScope.launch {
            repository.favorites.collect { favs ->
                _state.update { it.copy(favorites = favs) }
            }
        }
    }

    /** 权限就绪或下拉刷新时调用：重读相册聚合 + 当前时间线第一页。 */
    fun refresh() {
        loadAlbums()
        reloadPhotos()
    }

    // ---------- 时间线 ----------

    private fun reloadPhotos() {
        photosJob?.cancel()
        val filter = _state.value.filter
        _state.update { it.copy(photos = PagedItems(), photosLoading = true) }
        photosJob = workScope.launch {
            val page = runCatching {
                repository.loadPage(
                    MediaQuery(filter = filter, offset = 0, limit = MediaQuery.DEFAULT_PAGE_SIZE),
                )
            }.getOrNull()
            _state.update { s ->
                if (s.filter != filter) {
                    s
                } else if (page == null) {
                    s.copy(photosLoading = false, error = ERROR_LOAD_PHOTOS)
                } else {
                    s.copy(photos = PagedItems().append(page), photosLoading = false)
                }
            }
        }
    }

    fun selectFilter(filter: MediaFilter) {
        if (_state.value.filter == filter) return
        _state.update { it.copy(filter = filter, selection = it.selection.clear()) }
        reloadPhotos()
    }

    fun loadMorePhotos() {
        val s = _state.value
        if (s.photosLoading || !s.photos.hasMore || !s.photos.loaded) return
        val filter = s.filter
        val offset = s.photos.nextOffset
        _state.update { it.copy(photosLoading = true) }
        photosJob = workScope.launch {
            val page = runCatching {
                repository.loadPage(
                    MediaQuery(filter = filter, offset = offset, limit = MediaQuery.DEFAULT_PAGE_SIZE),
                )
            }.getOrNull()
            _state.update { st ->
                if (st.filter != filter || st.photos.nextOffset != offset) {
                    st.copy(photosLoading = false)
                } else if (page == null) {
                    st.copy(photosLoading = false, error = ERROR_LOAD_MORE)
                } else {
                    st.copy(photos = st.photos.append(page), photosLoading = false)
                }
            }
        }
    }

    // ---------- 相册 ----------

    fun loadAlbums() {
        albumsJob?.cancel()
        albumsJob = workScope.launch {
            val items = runCatching { repository.loadAllForAlbums() }.getOrNull()
            _state.update {
                if (items == null) {
                    it.copy(albumsLoaded = true, error = it.error ?: ERROR_LOAD_ALBUMS)
                } else {
                    it.copy(
                        albums = AlbumGrouper.group(items, it.albumSort),
                        albumsLoaded = true,
                        totalCount = items.size,
                    )
                }
            }
        }
    }

    fun openAlbum(album: Album) {
        albumJob?.cancel()
        _state.update {
            it.copy(
                albumOpen = AlbumRoute(album.bucketId, album.name),
                albumItems = PagedItems(),
                albumLoading = true,
                selection = it.selection.clear(),
            )
        }
        albumJob = workScope.launch {
            val page = runCatching {
                repository.loadPage(
                    MediaQuery(bucketId = album.bucketId, offset = 0, limit = MediaQuery.DEFAULT_PAGE_SIZE),
                )
            }.getOrNull()
            _state.update { s ->
                if (s.albumOpen?.bucketId != album.bucketId) {
                    s
                } else if (page == null) {
                    s.copy(albumLoading = false, error = ERROR_LOAD_PHOTOS)
                } else {
                    s.copy(albumItems = PagedItems().append(page), albumLoading = false)
                }
            }
        }
    }

    fun closeAlbum() {
        albumJob?.cancel()
        _state.update {
            it.copy(
                albumOpen = null,
                albumItems = PagedItems(),
                albumLoading = false,
                selection = it.selection.clear(),
            )
        }
    }

    fun loadMoreAlbum() {
        val s = _state.value
        val route = s.albumOpen ?: return
        if (s.albumLoading || !s.albumItems.hasMore || !s.albumItems.loaded) return
        val offset = s.albumItems.nextOffset
        _state.update { it.copy(albumLoading = true) }
        albumJob = workScope.launch {
            val page = runCatching {
                repository.loadPage(
                    MediaQuery(
                        bucketId = route.bucketId,
                        offset = offset,
                        limit = MediaQuery.DEFAULT_PAGE_SIZE,
                    ),
                )
            }.getOrNull()
            _state.update { st ->
                if (st.albumOpen?.bucketId != route.bucketId || st.albumItems.nextOffset != offset) {
                    st.copy(albumLoading = false)
                } else if (page == null) {
                    st.copy(albumLoading = false, error = ERROR_LOAD_MORE)
                } else {
                    st.copy(albumItems = st.albumItems.append(page), albumLoading = false)
                }
            }
        }
    }

    // ---------- 页签 / 网格密度 ----------

    fun selectTab(tab: GalleryTab) {
        if (_state.value.tab == tab) return
        _state.update { it.copy(tab = tab, selection = it.selection.clear()) }
        if (tab == GalleryTab.ALBUMS) loadAlbums()
    }

    fun setColumns(columns: GridColumns) {
        if (_state.value.columns == columns) return
        _state.update { it.copy(columns = columns) }
        preferences.saveColumns(columns.columns)
    }

    fun setAlbumSort(sort: AlbumSort) {
        if (_state.value.albumSort == sort) return
        _state.update { it.copy(albumSort = sort, albums = AlbumGrouper.sort(it.albums, sort)) }
        preferences.saveAlbumSort(sort)
    }

    // ---------- 桌面快捷方式 ----------

    /** 桌面长按快捷方式：关闭查看器 / 相册详情 / 多选，跳到对应筛选或页签。 */
    fun applyShortcut(shortcut: LauncherShortcut) {
        _state.update {
            it.copy(
                viewer = null,
                albumOpen = null,
                albumItems = PagedItems(),
                albumLoading = false,
                selection = it.selection.clear(),
            )
        }
        when (shortcut) {
            LauncherShortcut.FAVORITES -> {
                _state.update { it.copy(tab = GalleryTab.PHOTOS) }
                selectFilter(MediaFilter.FAVORITES)
            }
            LauncherShortcut.VIDEOS -> {
                _state.update { it.copy(tab = GalleryTab.PHOTOS) }
                selectFilter(MediaFilter.VIDEOS)
            }
            LauncherShortcut.ALBUMS -> selectTab(GalleryTab.ALBUMS)
        }
    }

    // ---------- 多选 ----------

    fun startSelection(id: Long) {
        _state.update { it.copy(selection = SelectionState.start(id)) }
    }

    fun toggleSelection(id: Long) {
        _state.update { it.copy(selection = it.selection.toggle(id)) }
    }

    /** 全选 / 取消全选（切换）。 */
    fun selectAll() {
        _state.update { s ->
            val ids = s.selectableItems.map { it.id }
            val selection = if (ids.isNotEmpty() && s.selection.selected.containsAll(ids)) {
                s.selection.clear()
            } else {
                s.selection.selectAll(ids)
            }
            s.copy(selection = selection)
        }
    }

    fun clearSelection() {
        _state.update { it.copy(selection = it.selection.clear()) }
    }

    // ---------- 查看器 ----------

    fun openViewer(origin: ViewerOrigin, itemId: Long) {
        _state.update { it.copy(viewer = ViewerRoute(origin, itemId), selection = it.selection.clear()) }
    }

    fun closeViewer() {
        _state.update { it.copy(viewer = null) }
    }

    // ---------- 收藏 ----------

    fun toggleFavorite(id: Long) {
        repository.toggleFavorite(id)
        val favorites = repository.favorites.value
        _state.update { s ->
            var next = s.copy(favorites = favorites)
            // 在「收藏」筛选下取消收藏：该项应立刻从列表消失，若正在查看则顺延到相邻项
            if (s.albumOpen == null && s.filter == MediaFilter.FAVORITES && s.tab == GalleryTab.PHOTOS && id !in favorites) {
                val before = next.photos.items
                val index = before.indexOfFirst { it.id == id }
                next = next.copy(
                    photos = next.photos.removeIds(setOf(id)),
                    selection = next.selection.remove(setOf(id)),
                )
                val viewer = next.viewer
                if (viewer != null && viewer.origin == ViewerOrigin.PHOTOS && viewer.itemId == id) {
                    val remaining = next.photos.items
                    val target = remaining.getOrNull(index) ?: remaining.getOrNull(index - 1)
                    next = next.copy(viewer = target?.let { viewer.copy(itemId = it.id) })
                }
            }
            next
        }
    }

    // ---------- 删除（系统确认后回调） ----------

    fun onDeleteConfirmed(ids: Set<Long>) {
        if (ids.isEmpty()) return
        repository.removeFavorites(ids)
        val favorites = repository.favorites.value
        _state.update { s ->
            val newPhotos = s.photos.removeIds(ids)
            val newAlbumItems = s.albumItems.removeIds(ids)
            var next = s.copy(
                photos = newPhotos,
                albumItems = newAlbumItems,
                selection = s.selection.remove(ids),
                favorites = favorites,
            )
            val viewer = next.viewer
            if (viewer != null && viewer.itemId in ids) {
                val oldList = s.viewerItems(viewer.origin)
                val newList = if (viewer.origin == ViewerOrigin.PHOTOS) newPhotos.items else newAlbumItems.items
                val index = oldList.indexOfFirst { it.id == viewer.itemId }.coerceAtLeast(0)
                val target = newList.getOrNull(index) ?: newList.getOrNull(index - 1)
                next = next.copy(viewer = target?.let { viewer.copy(itemId = it.id) })
            }
            next
        }
        // 删除可能让相册计数 / 封面变化
        loadAlbums()
    }

    fun consumeError() {
        _state.update { it.copy(error = null) }
    }

    companion object {
        const val ERROR_LOAD_PHOTOS = "读取相册失败，请稍后重试"
        const val ERROR_LOAD_MORE = "加载更多失败，请稍后重试"
        const val ERROR_LOAD_ALBUMS = "读取相册列表失败，请稍后重试"
        const val MSG_DELETE_UNSUPPORTED = "当前系统版本不支持应用内删除，请前往系统相册或文件管理删除"

        /** 供界面层按 origin 快速取列表。 */
        fun itemsFor(state: GalleryUiState, origin: ViewerOrigin): List<MediaItem> =
            state.viewerItems(origin)
    }
}
