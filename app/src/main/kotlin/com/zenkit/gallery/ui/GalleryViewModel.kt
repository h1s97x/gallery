package com.zenkit.gallery.ui

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenkit.gallery.domain.Album
import com.zenkit.gallery.domain.AlbumEditPolicy
import com.zenkit.gallery.domain.AlbumGrouper
import com.zenkit.gallery.domain.AlbumSort
import com.zenkit.gallery.domain.AlbumWriteResult
import com.zenkit.gallery.domain.CleanupAdvisor
import com.zenkit.gallery.domain.CleanupTab
import com.zenkit.gallery.domain.DeleteCapability
import com.zenkit.gallery.domain.GalleryPreferences
import com.zenkit.gallery.domain.GridColumns
import com.zenkit.gallery.domain.LauncherShortcut
import com.zenkit.gallery.domain.LocationAlbum
import com.zenkit.gallery.domain.LocationGrouper
import com.zenkit.gallery.domain.LocationProvider
import com.zenkit.gallery.domain.MediaFilter
import com.zenkit.gallery.domain.MediaFingerprint
import com.zenkit.gallery.domain.MediaFingerprintProvider
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.MediaQuery
import com.zenkit.gallery.domain.MediaRepository
import com.zenkit.gallery.domain.PagedItems
import com.zenkit.gallery.domain.PinnedAlbum
import com.zenkit.gallery.domain.PrivateEntry
import com.zenkit.gallery.domain.PrivateVault
import com.zenkit.gallery.domain.SelectionState
import com.zenkit.gallery.domain.TimelineScale
import com.zenkit.gallery.domain.TrashStore
import com.zenkit.gallery.domain.VaultLockPolicy
import com.zenkit.gallery.domain.VaultLockSnapshot
import com.zenkit.gallery.domain.VaultLockStore
import com.zenkit.gallery.domain.VaultPin
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 相册主 ViewModel：持有时间线（分页）、相册、收藏、多选、查看器路由以及
 * 时间轴缩放、图集置顶、最近删除、清理建议、地点、私密图集等状态。
 * 构造参数可注入 sdkInt / IO 调度器 / 外部协程作用域与本地存储实现，便于 JVM 单测同步驱动。
 */
class GalleryViewModel(
    private val repository: MediaRepository,
    private val preferences: GalleryPreferences,
    private val locationProvider: LocationProvider? = null,
    private val trashStore: TrashStore? = null,
    private val privateVault: PrivateVault? = null,
    private val vaultLockStore: VaultLockStore? = null,
    private val fingerprintProvider: MediaFingerprintProvider? = null,
    private val clockSec: () -> Long = { System.currentTimeMillis() / 1000L },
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
            pinnedOrder = preferences.loadPinnedOrder(),
            vaultConfigured = vaultLockStore?.isConfigured() ?: true,
            vaultLocked = vaultLockStore?.let { it.isConfigured() } ?: false,
            vaultHiddenEntry = vaultLockStore?.isHiddenEntry() ?: false,
            customAlbums = preferences.loadCustomAlbums(),
        ),
    )
    val state: StateFlow<GalleryUiState> = _state.asStateFlow()

    val canSystemDelete: Boolean get() = DeleteCapability.supportsSystemDelete(sdkInt)

    private var photosJob: Job? = null
    private var albumJob: Job? = null
    private var albumsJob: Job? = null
    private var cleanupFingerprints: Map<Long, MediaFingerprint> = emptyMap()
    private var pendingAlbumWrite: PendingAlbumWrite? = null

    private sealed interface PendingAlbumWrite {
        val items: List<MediaItem>
        val name: String
        val consentGranted: Boolean
        val title: String

        data class Rename(
            val bucketId: Long,
            override val items: List<MediaItem>,
            override val name: String,
            override val consentGranted: Boolean,
        ) : PendingAlbumWrite {
            override val title: String get() = "重命名相册「$name」"
        }

        data class Move(
            override val items: List<MediaItem>,
            override val name: String,
            override val consentGranted: Boolean,
        ) : PendingAlbumWrite {
            override val title: String get() = "移动 ${items.size} 项到「$name」"
        }
    }

    init {
        workScope.launch {
            repository.favorites.collect { favs ->
                _state.update { it.copy(favorites = favs) }
            }
        }
        workScope.launch {
            val vault = privateVault ?: return@launch
            val entries = runCatching { vault.list() }.getOrNull() ?: return@launch
            _state.update { s ->
                derivePrivateVisibility(
                    s.copy(privateEntries = entries, privateLoaded = true),
                    entries.map { e -> e.sourceId }.toSet(),
                )
            }
        }
        workScope.launch {
            // 启动时触发一次列表读取，顺带清理超过 30 天的最近删除副本
            val store = trashStore ?: return@launch
            runCatching { store.list() }
        }
    }

    /**
     * 私密图集隐藏集合变化后，同步重算依赖全量媒体的派生列表：
     * 相册聚合 / 总数、清理建议与已加载的地点图集都要排除被隐藏的原始媒体。
     */
    private fun derivePrivateVisibility(s: GalleryUiState, hidden: Set<Long>): GalleryUiState {
        if (s.allItems.isEmpty()) return s.copy(privateSourceIds = hidden)
        val visible = s.allItems.filterNot { it.id in hidden }
        val locations = s.locationAlbums.mapNotNull { album ->
            val rest = album.items.filterNot { it.id in hidden }
            if (rest.isEmpty()) {
                null
            } else {
                album.copy(
                    items = rest,
                    itemCount = rest.size,
                    coverId = rest.first().id,
                    coverIsVideo = rest.first().isVideo,
                    latestSec = rest.first().timelineSec,
                )
            }
        }
        return s.copy(
            privateSourceIds = hidden,
            albums = AlbumEditPolicy.mergePlaceholders(
                AlbumGrouper.group(visible, s.albumSort),
                s.customAlbums,
                s.albumSort,
            ),
            totalCount = visible.size,
            cleanup = if (s.cleanupLoaded) CleanupAdvisor.analyze(visible, cleanupFingerprints) else s.cleanup,
            locationAlbums = locations,
        )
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

    // ---------- 时间轴缩放 / 沉浸 / 日期视图 ----------

    fun setTimelineScale(scale: TimelineScale) {
        _state.update { if (it.timelineScale == scale) it else it.copy(timelineScale = scale) }
    }

    /** 左下角圆钮：日 → 月 → 年 → 日循环切换。 */
    fun cycleTimelineScale() {
        _state.update { it.copy(timelineScale = it.timelineScale.next()) }
    }

    /** 双指放大：切到更细的粒度（年 → 月 → 日）。 */
    fun zoomInTimeline() {
        _state.update { it.copy(timelineScale = it.timelineScale.zoomIn()) }
    }

    /** 双指缩小：切到更粗的粒度（日 → 月 → 年）。 */
    fun zoomOutTimeline() {
        _state.update { it.copy(timelineScale = it.timelineScale.zoomOut()) }
    }

    fun toggleImmersive() {
        _state.update { it.copy(immersive = !it.immersive) }
    }

    fun toggleDateHeaders() {
        _state.update { it.copy(showDateHeaders = !it.showDateHeaders) }
    }

    // ---------- 时间线本地搜索 ----------

    /** 更新搜索关键字；关键字变化时退出多选，避免跨结果集误操作。 */
    fun setSearchQuery(query: String) {
        if (_state.value.searchQuery == query) return
        _state.update { it.copy(searchQuery = query, selection = it.selection.clear()) }
    }

    fun clearSearch() {
        setSearchQuery("")
    }

    /** 右上角菜单「选择」：未选中任何项时进入多选模式。 */
    fun enterSelection() {
        if (_state.value.selection.active) return
        _state.update { it.copy(selection = SelectionState(active = true)) }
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
                    val visible = items.filterNot { item -> item.id in it.privateSourceIds }
                    it.copy(
                        albums = AlbumEditPolicy.mergePlaceholders(
                            AlbumGrouper.group(visible, it.albumSort),
                            it.customAlbums,
                            it.albumSort,
                        ),
                        albumsLoaded = true,
                        totalCount = visible.size,
                        allItems = items,
                        cleanup = if (it.cleanupLoaded) CleanupAdvisor.analyze(visible, cleanupFingerprints) else it.cleanup,
                    )
                }
            }
        }
    }

    fun openAlbum(album: Album) {
        albumJob?.cancel()
        _state.update {
            it.copy(
                albumOpen = AlbumRoute(album.bucketId, album.name, virtual = false),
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

    /** 打开虚拟图集（置顶卡片 / 媒体类型 / 地点）：条目已在内存中，不分页。 */
    fun openVirtualAlbum(name: String, items: List<MediaItem>) {
        albumJob?.cancel()
        _state.update {
            it.copy(
                albumOpen = AlbumRoute(AlbumRoute.VIRTUAL_BUCKET_ID, name, virtual = true),
                albumItems = PagedItems(
                    items = items,
                    nextOffset = items.size,
                    hasMore = false,
                    loaded = true,
                ),
                albumLoading = false,
                selection = it.selection.clear(),
            )
        }
    }

    fun openLocationAlbum(album: LocationAlbum) {
        openVirtualAlbum(album.name, album.items)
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
        if (route.virtual) return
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

    // ---------- 页签 / 网格密度 / 相册排序 / 置顶顺序 ----------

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

    fun movePinned(index: Int, delta: Int) {
        val current = _state.value.pinnedOrder
        val next = PinnedAlbum.move(current, index, delta)
        if (next == current) return
        _state.update { it.copy(pinnedOrder = next) }
        preferences.savePinnedOrder(next)
    }

    // ---------- 相册重命名 / 新建 / 移动 ----------

    /** 新建一个空相册占位；后续在「移动」里选择该相册即可把媒体写入真实目录。 */
    fun createAlbum(rawName: String) {
        val name = rawName.trim()
        val invalid = AlbumEditPolicy.validateName(name)
        if (invalid != null) {
            _state.update { it.copy(error = invalid) }
            return
        }
        val s = _state.value
        val exists = s.albums.any { it.name.equals(name, ignoreCase = true) || it.rawName.equals(name, ignoreCase = true) } ||
            s.customAlbums.any { it.equals(name, ignoreCase = true) }
        if (exists) {
            _state.update { it.copy(error = "已存在同名相册「$name」") }
            return
        }
        val next = s.customAlbums + name
        preferences.saveCustomAlbums(next)
        _state.update { st ->
            val real = st.albums.filter { it.bucketId >= 0 }
            st.copy(
                customAlbums = next,
                albums = AlbumEditPolicy.mergePlaceholders(real, next, st.albumSort),
                message = "已新建相册「$name」，多选照片后点移动即可加入",
            )
        }
    }

    /** 重命名相册：真实相册走 MediaStore 写入，本地占位相册直接改名。 */
    fun renameAlbum(bucketId: Long, rawName: String) {
        val name = rawName.trim()
        val invalid = AlbumEditPolicy.validateName(name)
        if (invalid != null) {
            _state.update { it.copy(error = invalid) }
            return
        }
        val s = _state.value
        val duplicate = s.albums.any {
            it.bucketId != bucketId && (it.name.equals(name, ignoreCase = true) || it.rawName.equals(name, ignoreCase = true))
        }
        if (duplicate) {
            _state.update { it.copy(error = "已存在同名相册「$name」") }
            return
        }
        if (bucketId < 0) {
            val oldName = s.albums.firstOrNull { it.bucketId == bucketId }?.name
                ?: s.customAlbums.firstOrNull { AlbumEditPolicy.placeholderBucketId(it) == bucketId }
                ?: s.customAlbums.firstOrNull { it.equals(name, ignoreCase = true) }
            if (oldName == null) {
                _state.update { it.copy(error = ERROR_ALBUM_WRITE) }
                return
            }
            val next = s.customAlbums.map { if (it.equals(oldName, ignoreCase = true)) name else it }
            preferences.saveCustomAlbums(next)
            _state.update { st ->
                val real = st.albums.filter { it.bucketId >= 0 }
                st.copy(
                    customAlbums = next,
                    albums = AlbumEditPolicy.mergePlaceholders(real, next, st.albumSort),
                    message = "已重命名为「$name」",
                )
            }
            return
        }
        val items = s.visibleAllItems.filter { it.bucketId == bucketId }.ifEmpty {
            if (s.albumOpen?.bucketId == bucketId) s.visibleAlbumItems else emptyList()
        }
        if (items.isEmpty()) {
            _state.update { it.copy(error = "相册里没有可重命名的项目") }
            return
        }
        executeAlbumWrite(PendingAlbumWrite.Rename(bucketId, items, name, consentGranted = false))
    }

    /** 把当前多选的媒体移动到已有或新建的相册（输入新名字会随写入创建目录）。 */
    fun moveSelectedToAlbum(rawName: String) {
        val name = rawName.trim()
        val invalid = AlbumEditPolicy.validateName(name)
        if (invalid != null) {
            _state.update { it.copy(error = invalid) }
            return
        }
        val s = _state.value
        val selected = s.selectableItems.filter { it.id in s.selection.selected }
        if (selected.isEmpty()) {
            _state.update { it.copy(error = "请先选择要移动的项目") }
            return
        }
        executeAlbumWrite(PendingAlbumWrite.Move(selected, name, consentGranted = false))
    }

    private fun executeAlbumWrite(op: PendingAlbumWrite) {
        workScope.launch {
            val result = runCatching {
                when (op) {
                    is PendingAlbumWrite.Rename -> repository.renameAlbum(op.items, op.name, op.consentGranted)
                    is PendingAlbumWrite.Move -> repository.moveToAlbum(op.items, op.name, op.consentGranted)
                }
            }.getOrNull()
            when (result) {
                is AlbumWriteResult.Success -> {
                    pendingAlbumWrite = null
                    onAlbumWriteSuccess(op, result.updated)
                }
                is AlbumWriteResult.RequiresConsent -> {
                    pendingAlbumWrite = op
                    _state.update { it.copy(pendingWriteConsent = WriteConsent(result.uris, op.title)) }
                }
                is AlbumWriteResult.Unsupported -> {
                    pendingAlbumWrite = null
                    _state.update { it.copy(pendingWriteConsent = null, error = result.message) }
                }
                is AlbumWriteResult.Failed -> {
                    pendingAlbumWrite = null
                    _state.update { it.copy(pendingWriteConsent = null, error = result.message) }
                }
                null -> {
                    pendingAlbumWrite = null
                    _state.update { it.copy(pendingWriteConsent = null, error = ERROR_ALBUM_WRITE) }
                }
            }
        }
    }

    private fun onAlbumWriteSuccess(op: PendingAlbumWrite, updated: Int) {
        _state.update { s ->
            val route = s.albumOpen
            val nextRoute = if (op is PendingAlbumWrite.Rename && route?.bucketId == op.bucketId) {
                route.copy(name = op.name)
            } else {
                route
            }
            val nextAlbums = if (op is PendingAlbumWrite.Rename) {
                s.albums.map { album ->
                    if (album.bucketId == op.bucketId) album.copy(name = op.name, rawName = op.name) else album
                }
            } else {
                s.albums
            }
            s.copy(
                pendingWriteConsent = null,
                selection = if (op is PendingAlbumWrite.Move) s.selection.clear() else s.selection,
                albumOpen = nextRoute,
                albums = nextAlbums,
                message = when (op) {
                    is PendingAlbumWrite.Rename -> "已重命名为「${op.name}」"
                    is PendingAlbumWrite.Move -> "已移动 $updated 项到「${op.name}」"
                },
            )
        }
        loadAlbums()
        if (op is PendingAlbumWrite.Move) {
            reloadPhotos()
            val route = _state.value.albumOpen
            if (route != null && !route.virtual) reloadAlbum(route)
        }
    }

    /** 界面层清除已触发的授权请求，避免旋转后重复弹窗。 */
    fun clearWriteConsent() {
        _state.update { it.copy(pendingWriteConsent = null) }
    }

    /** 系统写入授权弹窗返回结果：同意后带授权重试挂起的相册写入。 */
    fun onWriteConsentResult(granted: Boolean) {
        val pending = pendingAlbumWrite
        if (pending == null) {
            _state.update { it.copy(pendingWriteConsent = null) }
            return
        }
        if (!granted) {
            pendingAlbumWrite = null
            _state.update { it.copy(pendingWriteConsent = null, message = "已取消修改") }
            return
        }
        val retry = when (pending) {
            is PendingAlbumWrite.Rename -> pending.copy(consentGranted = true)
            is PendingAlbumWrite.Move -> pending.copy(consentGranted = true)
        }
        executeAlbumWrite(retry)
    }

    private fun reloadAlbum(route: AlbumRoute) {
        albumJob?.cancel()
        _state.update { it.copy(albumItems = PagedItems(), albumLoading = true) }
        albumJob = workScope.launch {
            val page = runCatching {
                repository.loadPage(
                    MediaQuery(bucketId = route.bucketId, offset = 0, limit = MediaQuery.DEFAULT_PAGE_SIZE),
                )
            }.getOrNull()
            _state.update { s ->
                if (s.albumOpen?.bucketId != route.bucketId) {
                    s
                } else if (page == null) {
                    s.copy(albumLoading = false, error = ERROR_LOAD_PHOTOS)
                } else {
                    s.copy(albumItems = PagedItems().append(page), albumLoading = false)
                }
            }
        }
    }

    // ---------- 更多项目：最近删除 / 清理建议 / 地点 / 私密图集 ----------

    fun openExtra(screen: ExtraScreen) {
        _state.update { it.copy(extraScreen = screen, selection = it.selection.clear()) }
        when (screen) {
            ExtraScreen.TRASH -> loadTrash()
            ExtraScreen.CLEANUP -> loadCleanup()
            ExtraScreen.LOCATIONS -> loadLocations()
            ExtraScreen.PRIVATE -> {
                refreshVaultLock()
                loadPrivate()
            }
        }
    }

    fun closeExtra() {
        privateVault?.clearCache()
        _state.update {
            it.copy(
                extraScreen = null,
                privatePicking = false,
                privateSelectedIds = emptySet(),
                trashSelectedIds = emptySet(),
                selection = it.selection.clear(),
            )
        }
        refreshVaultLock()
        lockVaultIfConfigured()
    }

    // ----- 私密图集密码锁 -----

    private fun snapshotOf(s: GalleryUiState, hidden: Boolean): VaultLockSnapshot = VaultLockSnapshot(
        configured = s.vaultConfigured,
        locked = s.vaultLocked,
        failedAttempts = s.vaultFailedAttempts,
        lockoutUntilSec = s.vaultLockoutUntilSec,
        hiddenEntry = hidden,
    )

    private fun refreshVaultLock() {
        val store = vaultLockStore ?: return
        val configured = store.isConfigured()
        _state.update { s ->
            val snapshot = VaultLockSnapshot(
                configured = configured,
                locked = s.vaultLocked,
                failedAttempts = s.vaultFailedAttempts,
                lockoutUntilSec = s.vaultLockoutUntilSec,
                hiddenEntry = store.isHiddenEntry(),
            )
            val next = if (configured) VaultLockPolicy.entering(snapshot) else snapshot.copy(locked = false)
            s.copy(
                vaultConfigured = next.configured,
                vaultLocked = next.locked,
                vaultHiddenEntry = next.hiddenEntry,
            )
        }
    }

    private fun applyVaultSnapshot(snapshot: VaultLockSnapshot) {
        _state.update { s ->
            s.copy(
                vaultConfigured = snapshot.configured,
                vaultLocked = snapshot.locked,
                vaultFailedAttempts = snapshot.failedAttempts,
                vaultLockoutUntilSec = snapshot.lockoutUntilSec,
                vaultHiddenEntry = snapshot.hiddenEntry,
                privatePicking = if (snapshot.locked) false else s.privatePicking,
                privateSelectedIds = if (snapshot.locked) emptySet() else s.privateSelectedIds,
            )
        }
        if (snapshot.locked) privateVault?.clearCache()
    }

    private fun lockVaultIfConfigured() {
        val store = vaultLockStore ?: return
        if (!store.isConfigured()) return
        _state.update { s ->
            val next = VaultLockPolicy.lock(snapshotOf(s, store.isHiddenEntry()))
            s.copy(
                vaultConfigured = next.configured,
                vaultLocked = next.locked,
                vaultFailedAttempts = next.failedAttempts,
                vaultLockoutUntilSec = next.lockoutUntilSec,
                privatePicking = if (next.locked) false else s.privatePicking,
                privateSelectedIds = if (next.locked) emptySet() else s.privateSelectedIds,
            )
        }
        privateVault?.clearCache()
    }

    /** 首次为私密图集设置 4–8 位数字密码，成功后直接进入已解锁状态。 */
    fun setupVaultPin(pin: String): Boolean {
        val store = vaultLockStore ?: return false
        if (!VaultPin.isValid(pin)) return false
        workScope.launch {
            val ok = runCatching { withContext(io) { store.savePin(pin) } }.isSuccess
            if (!ok) return@launch
            _state.update { s ->
                val next = VaultLockPolicy.afterConfigured(snapshotOf(s, store.isHiddenEntry()))
                s.copy(
                    vaultConfigured = next.configured,
                    vaultLocked = next.locked,
                    vaultFailedAttempts = next.failedAttempts,
                    vaultLockoutUntilSec = next.lockoutUntilSec,
                )
            }
        }
        return true
    }

    /** 用数字密码解锁；连续输错 5 次锁定 30 秒。 */
    fun unlockVault(pin: String) {
        val store = vaultLockStore ?: return
        workScope.launch {
            val now = clockSec()
            val snapshot = snapshotOf(_state.value, store.isHiddenEntry())
            val valid = withContext(io) {
                VaultPin.isValid(pin) &&
                    !VaultLockPolicy.isLockedOut(snapshot, now) &&
                    store.verifyPin(pin)
            }
            val decision = VaultLockPolicy.unlock(snapshot, now, valid)
            applyVaultSnapshot(decision.snapshot)
        }
    }

    /** 系统生物识别验证通过后解锁（仅在已设置密码且已锁定时生效）。 */
    fun unlockVaultWithBiometric() {
        val store = vaultLockStore ?: return
        if (!store.isConfigured()) return
        _state.update { s ->
            s.copy(
                vaultConfigured = s.vaultConfigured,
                vaultLocked = false,
                vaultFailedAttempts = 0,
                vaultLockoutUntilSec = 0L,
                vaultHiddenEntry = store.isHiddenEntry(),
            )
        }
    }

    /** 手动锁定私密图集。 */
    fun lockVault() {
        val store = vaultLockStore ?: return
        if (!store.isConfigured()) return
        lockVaultIfConfigured()
    }

    /** 应用退到后台时自动锁定私密图集并清理解密缓存。 */
    fun onAppBackgrounded() {
        val store = vaultLockStore
        if (store != null && store.isConfigured()) {
            lockVaultIfConfigured()
        } else {
            privateVault?.clearCache()
        }
    }

    fun setVaultHiddenEntry(hidden: Boolean) {
        val store = vaultLockStore ?: return
        store.setHiddenEntry(hidden)
        _state.update { it.copy(vaultHiddenEntry = hidden) }
    }

    // ----- 最近删除 -----

    fun loadTrash() {
        val store = trashStore ?: run {
            _state.update { it.copy(trashLoaded = true) }
            return
        }
        _state.update { it.copy(trashLoading = true) }
        workScope.launch {
            val list = runCatching { store.list() }.getOrNull()
            _state.update { s ->
                val next = list ?: s.trash
                val ids = next.map { it.id }.toSet()
                s.copy(
                    trash = next,
                    trashLoaded = true,
                    trashLoading = false,
                    trashSelectedIds = s.trashSelectedIds intersect ids,
                )
            }
        }
    }

    /** 系统删除弹窗前把待删媒体复制到应用私有目录，返回副本条目 id。 */
    suspend fun snapshotForTrash(ids: Set<Long>): List<String> {
        if (ids.isEmpty()) return emptyList()
        val store = trashStore ?: return emptyList()
        val items = itemsForDelete(ids)
        if (items.isEmpty()) return emptyList()
        return runCatching { store.snapshot(items) }.getOrDefault(emptyList())
    }

    /** 用户取消系统删除弹窗时丢弃刚建的副本。 */
    suspend fun discardTrashSnapshot(entryIds: List<String>) {
        if (entryIds.isEmpty()) return
        val store = trashStore ?: return
        runCatching { store.discard(entryIds) }
    }

    fun deleteTrash(entryIds: Set<String>) {
        if (entryIds.isEmpty()) return
        val store = trashStore ?: return
        workScope.launch {
            runCatching { store.delete(entryIds) }
            _state.update { it.copy(trashSelectedIds = it.trashSelectedIds - entryIds) }
            loadTrash()
        }
    }

    fun emptyTrash() {
        deleteTrash(_state.value.trash.map { it.id }.toSet())
    }

    fun restoreTrash(entryIds: Set<String>) {
        if (entryIds.isEmpty()) return
        val store = trashStore ?: return
        workScope.launch {
            val restored = runCatching { store.restore(entryIds) }.getOrDefault(emptySet())
            if (restored.isNotEmpty()) {
                _state.update { it.copy(trashSelectedIds = it.trashSelectedIds - restored) }
            }
            loadTrash()
            if (restored.isNotEmpty()) {
                refresh()
                val message = if (restored.size < entryIds.size) {
                    "已恢复 ${restored.size} 项到系统相册，${entryIds.size - restored.size} 项失败"
                } else {
                    "已恢复 ${restored.size} 项到系统相册"
                }
                _state.update { it.copy(message = message) }
            } else {
                _state.update { it.copy(message = MSG_TRASH_RESTORE_FAILED) }
            }
        }
    }

    /** 最近删除多选：切换单项选中。 */
    fun toggleTrashSelection(entryId: String) {
        _state.update { s ->
            val next = if (entryId in s.trashSelectedIds) s.trashSelectedIds - entryId else s.trashSelectedIds + entryId
            s.copy(trashSelectedIds = next)
        }
    }

    /** 最近删除多选：全选 / 取消全选。 */
    fun toggleSelectAllTrash() {
        _state.update { s ->
            val all = s.trash.map { it.id }.toSet()
            s.copy(trashSelectedIds = if (all.isNotEmpty() && s.trashSelectedIds.containsAll(all)) emptySet() else all)
        }
    }

    fun clearTrashSelection() {
        _state.update { it.copy(trashSelectedIds = emptySet()) }
    }

    fun restoreSelectedTrash() {
        restoreTrash(_state.value.trashSelectedIds)
    }

    fun deleteSelectedTrash() {
        deleteTrash(_state.value.trashSelectedIds)
    }

    // ----- 清理建议 -----

    fun setCleanupTab(tab: CleanupTab) {
        _state.update { it.copy(cleanupTab = tab, selection = it.selection.clear()) }
    }

    fun loadCleanup() {
        if (_state.value.cleanupLoading) return
        _state.update { it.copy(cleanupLoading = true) }
        workScope.launch {
            val items = runCatching { repository.loadAllForAlbums() }.getOrNull()
            if (items != null) {
                val hidden = _state.value.privateSourceIds
                val visible = items.filterNot { item -> item.id in hidden }
                cleanupFingerprints = computeFingerprints(visible)
            }
            _state.update { s ->
                if (items == null) {
                    s.copy(cleanupLoading = false, cleanupLoaded = true, error = s.error ?: ERROR_LOAD_ALBUMS)
                } else {
                    val visible = items.filterNot { item -> item.id in s.privateSourceIds }
                    s.copy(
                        albums = AlbumEditPolicy.mergePlaceholders(
                            AlbumGrouper.group(visible, s.albumSort),
                            s.customAlbums,
                            s.albumSort,
                        ),
                        albumsLoaded = true,
                        totalCount = visible.size,
                        allItems = items,
                        cleanup = CleanupAdvisor.analyze(visible, cleanupFingerprints),
                        cleanupLoaded = true,
                        cleanupLoading = false,
                    )
                }
            }
        }
    }

    private suspend fun computeFingerprints(items: List<MediaItem>): Map<Long, MediaFingerprint> {
        val provider = fingerprintProvider ?: return emptyMap()
        return runCatching { provider.fingerprints(items) }.getOrNull().orEmpty()
    }

    // ----- 地点 -----

    fun loadLocations() {
        if (_state.value.locationsLoading) return
        val provider = locationProvider ?: run {
            _state.update { it.copy(locationsLoaded = true) }
            return
        }
        _state.update { it.copy(locationsLoading = true) }
        workScope.launch {
            val items = runCatching { repository.loadAllForAlbums() }.getOrNull()
            if (items == null) {
                _state.update { it.copy(locationsLoading = false, locationsLoaded = true, error = it.error ?: ERROR_LOAD_ALBUMS) }
                return@launch
            }
            val visible = items.filterNot { item -> item.id in _state.value.privateSourceIds }
            val locations = runCatching { provider.readLocations(visible) }.getOrDefault(emptyMap())
            val grouped = withContext(io) { LocationGrouper.group(visible, locations) }
            _state.update { s ->
                s.copy(
                    albums = AlbumEditPolicy.mergePlaceholders(
                        AlbumGrouper.group(visible, s.albumSort),
                        s.customAlbums,
                        s.albumSort,
                    ),
                    albumsLoaded = true,
                    totalCount = visible.size,
                    allItems = items,
                    locationAlbums = grouped,
                    locationsLoaded = true,
                    locationsLoading = false,
                )
            }
        }
    }

    // ----- 私密图集 -----

    fun loadPrivate() {
        val vault = privateVault ?: run {
            _state.update { it.copy(privateLoaded = true) }
            return
        }
        _state.update { it.copy(privateLoading = true) }
        workScope.launch {
            val entries = runCatching { vault.list() }.getOrNull()
            _state.update { s ->
                if (entries == null) {
                    s.copy(privateLoading = false, privateLoaded = true)
                } else {
                    derivePrivateVisibility(
                        s.copy(
                            privateEntries = entries,
                            privateLoaded = true,
                            privateLoading = false,
                            privateSelectedIds = s.privateSelectedIds intersect entries.map { e -> e.id }.toSet(),
                        ),
                        entries.map { e -> e.sourceId }.toSet(),
                    )
                }
            }
        }
    }

    fun startPrivatePick() {
        _state.update { it.copy(privatePicking = true, selection = it.selection.clear()) }
    }

    fun cancelPrivatePick() {
        _state.update { it.copy(privatePicking = false, selection = it.selection.clear()) }
    }

    /**
     * 把选中媒体加密复制进应用私有目录；返回成功加入的原始媒体 id。
     * 原始媒体随后由界面层发起系统删除弹窗（不写入最近删除）。
     */
    suspend fun addToPrivate(ids: Set<Long>): Set<Long> {
        if (ids.isEmpty()) return emptySet()
        val vault = privateVault ?: return emptySet()
        val items = itemsForDelete(ids)
        if (items.isEmpty()) return emptySet()
        val added = runCatching { vault.add(items) }.getOrDefault(emptyList())
        if (added.isEmpty()) return emptySet()
        val sourceIds = added.map { it.sourceId }.toSet()
        _state.update { s ->
            val entries = (added + s.privateEntries).distinctBy { it.id }.sortedByDescending { it.addedAtSec }
            derivePrivateVisibility(
                s.copy(
                    privateEntries = entries,
                    privateLoaded = true,
                    privatePicking = false,
                    selection = s.selection.clear(),
                ),
                s.privateSourceIds + sourceIds,
            )
        }
        return sourceIds
    }

    fun removePrivateEntries(entryIds: Set<String>) {
        if (entryIds.isEmpty()) return
        val vault = privateVault ?: return
        workScope.launch {
            runCatching { vault.remove(entryIds) }
            val entries = runCatching { vault.list() }.getOrNull() ?: _state.value.privateEntries.filterNot { it.id in entryIds }
            _state.update { s ->
                derivePrivateVisibility(
                    s.copy(
                        privateEntries = entries,
                        privateSelectedIds = s.privateSelectedIds - entryIds,
                    ),
                    entries.map { e -> e.sourceId }.toSet(),
                )
            }
            if (_state.value.locationsLoaded) loadLocations()
        }
    }

    // 私密图集多选与批量移出

    /** 切换某个私密条目的选中状态；未知或已不存在的条目忽略。 */
    fun togglePrivateSelection(entryId: String) {
        _state.update { s ->
            if (s.privateEntries.none { it.id == entryId }) return@update s
            val next = if (entryId in s.privateSelectedIds) s.privateSelectedIds - entryId else s.privateSelectedIds + entryId
            s.copy(privateSelectedIds = next)
        }
    }

    /** 全选 / 取消全选私密条目。 */
    fun toggleSelectAllPrivate() {
        _state.update { s ->
            val ids = s.privateEntries.map { it.id }.toSet()
            val next = if (ids.isNotEmpty() && s.privateSelectedIds.containsAll(ids)) emptySet() else ids
            s.copy(privateSelectedIds = next)
        }
    }

    fun clearPrivateSelection() {
        _state.update { if (it.privateSelectedIds.isEmpty()) it else it.copy(privateSelectedIds = emptySet()) }
    }

    /** 批量移出当前选中的私密条目；空选为空操作。 */
    fun restoreSelectedPrivate() {
        val selected = _state.value.privateSelectedIds
        if (selected.isEmpty()) return
        restorePrivateEntries(selected)
    }

    /**
     * 把私密条目解密写回系统媒体库（GalleryRestore 目录）并从私密图集移除；
     * 成功后刷新时间线与图集，失败条目继续保留在私密图集。
     */
    fun restorePrivateEntries(entryIds: Set<String>) {
        if (entryIds.isEmpty()) return
        val vault = privateVault ?: return
        workScope.launch {
            val restored = runCatching { vault.restore(entryIds) }.getOrDefault(emptySet())
            val entries = runCatching { vault.list() }.getOrNull()
                ?: _state.value.privateEntries.filterNot { it.id in restored }
            val message = when {
                restored.isEmpty() -> MSG_PRIVATE_RESTORE_FAILED
                restored.size < entryIds.size ->
                    "已移出 ${restored.size} 项到系统相册，${entryIds.size - restored.size} 项失败"
                else -> "已移出 ${restored.size} 项到系统相册"
            }
            _state.update { s ->
                derivePrivateVisibility(
                    s.copy(
                        privateEntries = entries,
                        privateSelectedIds = s.privateSelectedIds - entryIds,
                        message = message,
                    ),
                    entries.map { e -> e.sourceId }.toSet(),
                )
            }
            if (restored.isNotEmpty()) refresh()
            if (_state.value.locationsLoaded) loadLocations()
        }
    }

    suspend fun readPrivateBytes(entry: PrivateEntry): ByteArray? =
        privateVault?.let { runCatching { it.readBytes(entry) }.getOrNull() }

    suspend fun exportPrivateForPlayback(entry: PrivateEntry): File? =
        privateVault?.let { runCatching { it.exportForPlayback(entry) }.getOrNull() }

    suspend fun exportPrivateForShare(entry: PrivateEntry): File? =
        privateVault?.let { runCatching { it.exportForShare(entry) }.getOrNull() }

    fun clearPrivateShareCache() {
        privateVault?.clearShareCache()
    }

    // ---------- 桌面快捷方式 ----------

    /** 桌面长按快捷方式：关闭查看器 / 相册详情 / 二级页面 / 多选，跳到对应筛选或页签。 */
    fun applyShortcut(shortcut: LauncherShortcut) {
        _state.update {
            it.copy(
                viewer = null,
                albumOpen = null,
                albumItems = PagedItems(),
                albumLoading = false,
                extraScreen = null,
                privatePicking = false,
                privateSelectedIds = emptySet(),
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

    /** 按 id 集合直接设定多选（清理建议的「可删项全选」、私密图集选择器使用）。 */
    fun selectIds(ids: Collection<Long>) {
        _state.update { s ->
            s.copy(selection = if (ids.isEmpty()) s.selection.clear() else s.selection.selectAll(ids))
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
                    val remaining = next.visiblePhotos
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
        cleanupFingerprints = cleanupFingerprints - ids
        repository.removeFavorites(ids)
        val favorites = repository.favorites.value
        _state.update { s ->
            val newPhotos = s.photos.removeIds(ids)
            val newAlbumItems = s.albumItems.removeIds(ids)
            val remainingAll = s.allItems.filterNot { it.id in ids }
            var next = s.copy(
                photos = newPhotos,
                albumItems = newAlbumItems,
                allItems = remainingAll,
                selection = s.selection.remove(ids),
                favorites = favorites,
                cleanup = if (s.cleanupLoaded) {
                    CleanupAdvisor.analyze(
                        remainingAll.filterNot { it.id in s.privateSourceIds },
                        cleanupFingerprints,
                    )
                } else {
                    s.cleanup
                },
                locationAlbums = s.locationAlbums.mapNotNull { album ->
                    val rest = album.items.filterNot { it.id in ids }
                    if (rest.isEmpty()) {
                        null
                    } else {
                        album.copy(
                            items = rest,
                            itemCount = rest.size,
                            coverId = rest.first().id,
                            coverIsVideo = rest.first().isVideo,
                            latestSec = rest.first().timelineSec,
                        )
                    }
                },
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
        if (_state.value.trashLoaded) loadTrash()
        // 删除可能让相册计数 / 封面变化
        loadAlbums()
    }

    /** 按 id 从当前各列表里找出完整媒体记录（删除 / 私密 / 最近删除前使用）。 */
    fun itemsForDelete(ids: Set<Long>): List<MediaItem> {
        if (ids.isEmpty()) return emptyList()
        val s = _state.value
        val sources = listOf(
            s.photos.items,
            s.albumItems.items,
            s.allItems,
            s.cleanup.bigFiles,
            s.cleanup.screenshots,
            s.cleanup.duplicateRemovable,
        )
        return sources.asSequence()
            .flatten()
            .filter { it.id in ids }
            .distinctBy { it.id }
            .toList()
    }

    fun consumeError() {
        _state.update { it.copy(error = null) }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    companion object {
        const val ERROR_LOAD_PHOTOS = "读取相册失败，请稍后重试"
        const val ERROR_LOAD_MORE = "加载更多失败，请稍后重试"
        const val ERROR_LOAD_ALBUMS = "读取相册列表失败，请稍后重试"
        const val ERROR_ALBUM_WRITE = "修改相册失败，请稍后重试"
        const val MSG_DELETE_UNSUPPORTED = "当前系统版本不支持应用内删除，请前往系统相册或文件管理删除"
        const val MSG_TRASH_RESTORE_FAILED = "恢复失败，请检查存储空间后重试"
        const val MSG_PRIVATE_RESTORE_FAILED = "移出失败，请检查存储空间后重试"

        /** 供界面层按 origin 快速取列表。 */
        fun itemsFor(state: GalleryUiState, origin: ViewerOrigin): List<MediaItem> =
            state.viewerItems(origin)
    }
}
