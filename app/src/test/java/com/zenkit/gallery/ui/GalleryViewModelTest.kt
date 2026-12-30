package com.zenkit.gallery.ui

import com.zenkit.gallery.domain.Album
import com.zenkit.gallery.domain.AlbumSort
import com.zenkit.gallery.domain.AlbumWriteResult
import com.zenkit.gallery.domain.FavoritesCodec
import com.zenkit.gallery.domain.GalleryPreferences
import com.zenkit.gallery.domain.GridColumns
import com.zenkit.gallery.domain.LauncherShortcut
import com.zenkit.gallery.domain.MediaFilter
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.MediaPage
import com.zenkit.gallery.domain.MediaQuery
import com.zenkit.gallery.domain.MediaRepository
import com.zenkit.gallery.sampleItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 内存假仓库：按 MediaStoreSource 的约定做过滤、bucket 筛选与 offset/limit 分页。 */
internal class FakeRepository(initial: List<MediaItem>) : MediaRepository {
    var items: List<MediaItem> = initial.sortedWith(
        compareByDescending<MediaItem> { it.dateAddedSec }.thenByDescending { it.id },
    )
    private val _favorites = MutableStateFlow<Set<Long>>(emptySet())
    override val favorites: StateFlow<Set<Long>> = _favorites

    val queries = mutableListOf<MediaQuery>()
    var failNextPage = false
    var failAlbums = false

    fun seedFavorites(ids: Set<Long>) {
        _favorites.value = ids
    }

    /** 模拟系统确认删除后 MediaStore 里已不存在这些条目。 */
    fun deleteFromStore(ids: Set<Long>) {
        items = items.filterNot { it.id in ids }
    }

    override suspend fun loadPage(query: MediaQuery): MediaPage {
        queries += query
        if (failNextPage) {
            failNextPage = false
            throw IllegalStateException("page boom")
        }
        val filtered = items.filter { item ->
            if (query.bucketId != null) {
                item.bucketId == query.bucketId
            } else {
                query.filter.matches(item, _favorites.value)
            }
        }
        val slice = filtered.drop(query.offset).take(query.limit)
        val next = query.offset + slice.size
        return MediaPage(items = slice, nextOffset = next, hasMore = next < filtered.size)
    }

    override suspend fun loadAllForAlbums(): List<MediaItem> {
        if (failAlbums) throw IllegalStateException("albums boom")
        return items
    }

    override fun toggleFavorite(id: Long) {
        _favorites.value = FavoritesCodec.toggle(_favorites.value, id)
    }

    override fun removeFavorites(ids: Set<Long>) {
        _favorites.value = _favorites.value - ids
    }

    val renameCalls = mutableListOf<Triple<List<MediaItem>, String, Boolean>>()
    val moveCalls = mutableListOf<Triple<List<MediaItem>, String, Boolean>>()
    var renameResult: ((List<MediaItem>, String, Boolean) -> AlbumWriteResult)? = null
    var moveResult: ((List<MediaItem>, String, Boolean) -> AlbumWriteResult)? = null

    override suspend fun renameAlbum(
        items: List<MediaItem>,
        newName: String,
        consentGranted: Boolean,
    ): AlbumWriteResult {
        renameCalls += Triple(items, newName, consentGranted)
        renameResult?.let { return it(items, newName, consentGranted) }
        return if (!consentGranted) {
            AlbumWriteResult.RequiresConsent(items.map { it.contentUri })
        } else {
            val ids = items.map { it.id }.toSet()
            this.items = this.items.map { if (it.id in ids) it.copy(bucketName = newName) else it }
            AlbumWriteResult.Success(items.size)
        }
    }

    override suspend fun moveToAlbum(
        items: List<MediaItem>,
        albumName: String,
        consentGranted: Boolean,
    ): AlbumWriteResult {
        moveCalls += Triple(items, albumName, consentGranted)
        moveResult?.let { return it(items, albumName, consentGranted) }
        return if (!consentGranted) {
            AlbumWriteResult.RequiresConsent(items.map { it.contentUri })
        } else {
            val ids = items.map { it.id }.toSet()
            this.items = this.items.map { if (it.id in ids) it.copy(bucketName = albumName) else it }
            AlbumWriteResult.Success(items.size)
        }
    }
}

internal class FakePreferences(
    initialColumns: Int = GridColumns.DEFAULT.columns,
    initialAlbumSort: AlbumSort = AlbumSort.DEFAULT,
    initialPinnedOrder: List<com.zenkit.gallery.domain.PinnedAlbum> = com.zenkit.gallery.domain.PinnedAlbum.DEFAULT_ORDER,
    initialCustomAlbums: List<String> = emptyList(),
) : GalleryPreferences {
    var columns: Int = initialColumns
    val saved = mutableListOf<Int>()
    var albumSort: AlbumSort = initialAlbumSort
    val savedAlbumSorts = mutableListOf<AlbumSort>()
    var pinnedOrder: List<com.zenkit.gallery.domain.PinnedAlbum> = initialPinnedOrder
    val savedPinnedOrders = mutableListOf<List<com.zenkit.gallery.domain.PinnedAlbum>>()

    override fun loadColumns(): Int = columns

    override fun saveColumns(columns: Int) {
        this.columns = columns
        saved += columns
    }

    override fun loadAlbumSort(): AlbumSort = albumSort

    override fun saveAlbumSort(sort: AlbumSort) {
        albumSort = sort
        savedAlbumSorts += sort
    }

    override fun loadPinnedOrder(): List<com.zenkit.gallery.domain.PinnedAlbum> = pinnedOrder

    override fun savePinnedOrder(order: List<com.zenkit.gallery.domain.PinnedAlbum>) {
        pinnedOrder = order
        savedPinnedOrders += order
    }

    var customAlbums: List<String> = initialCustomAlbums
    val savedCustomAlbums = mutableListOf<List<String>>()

    override fun loadCustomAlbums(): List<String> = customAlbums

    override fun saveCustomAlbums(albums: List<String>) {
        customAlbums = albums
        savedCustomAlbums += albums
    }
}

class GalleryViewModelTest {

    private fun newViewModel(
        repo: FakeRepository,
        prefs: FakePreferences = FakePreferences(),
        sdkInt: Int = 36,
    ): GalleryViewModel = GalleryViewModel(
        repository = repo,
        preferences = prefs,
        sdkInt = sdkInt,
        scope = CoroutineScope(Dispatchers.Unconfined),
    )

    @Test
    fun refreshLoadsFirstPageAlbumsAndTotalCount() {
        val repo = FakeRepository(
            (1L..70L).map { sampleItem(it, bucketId = 100L, bucketName = "Camera") } +
                (71L..130L).map { sampleItem(it, bucketId = 200L, bucketName = "Screenshots") },
        )
        val vm = newViewModel(repo)
        vm.refresh()

        val state = vm.state.value
        assertTrue(state.photos.loaded)
        assertFalse(state.photosLoading)
        assertEquals(60, state.photos.items.size)
        assertEquals(60, state.photos.nextOffset)
        assertTrue(state.photos.hasMore)
        assertEquals(130, state.totalCount)
        assertTrue(state.albumsLoaded)
        assertEquals(listOf("Screenshots", "Camera"), state.albums.map { it.rawName })
        assertEquals(MediaFilter.ALL, repo.queries.single().filter)
    }

    @Test
    fun loadMorePhotosPagesUntilEndThenStops() {
        val repo = FakeRepository((1L..130L).map { sampleItem(it) })
        val vm = newViewModel(repo)
        vm.refresh()
        assertEquals(1, repo.queries.size)

        vm.loadMorePhotos()
        var state = vm.state.value
        assertEquals(120, state.photos.items.size)
        assertEquals(120, state.photos.nextOffset)
        assertTrue(state.photos.hasMore)
        assertFalse(state.photosLoading)
        assertEquals(60, repo.queries.last().offset)

        vm.loadMorePhotos()
        state = vm.state.value
        assertEquals(130, state.photos.items.size)
        assertEquals(130, state.photos.nextOffset)
        assertFalse(state.photos.hasMore)
        assertEquals(130, state.photos.items.map { it.id }.distinct().size)

        val queryCount = repo.queries.size
        vm.loadMorePhotos()
        assertEquals(queryCount, repo.queries.size, "没有更多数据时不再发查询")
    }

    @Test
    fun loadMorePhotosIgnoredBeforeFirstPageLoaded() {
        val repo = FakeRepository((1L..10L).map { sampleItem(it) })
        val vm = newViewModel(repo)
        vm.loadMorePhotos()
        assertTrue(repo.queries.isEmpty())
        assertFalse(vm.state.value.photosLoading)
    }

    @Test
    fun selectFilterReloadsFromScratchAndClearsSelection() {
        val repo = FakeRepository(
            (1L..5L).map { sampleItem(it) } + (6L..8L).map { sampleItem(it, isVideo = true) },
        )
        val vm = newViewModel(repo)
        vm.refresh()
        vm.startSelection(1L)

        vm.selectFilter(MediaFilter.VIDEOS)
        var state = vm.state.value
        assertEquals(MediaFilter.VIDEOS, state.filter)
        assertFalse(state.selection.active)
        assertTrue(state.photos.items.all { it.isVideo })
        assertEquals(listOf(8L, 7L, 6L), state.photos.items.map { it.id })
        assertEquals(0, repo.queries.last().offset)
        assertFalse(state.photos.hasMore)

        vm.selectFilter(MediaFilter.IMAGES)
        state = vm.state.value
        assertTrue(state.photos.items.all { !it.isVideo })
        assertEquals(5, state.photos.items.size)

        // 没有收藏时「收藏」筛选直接得到空列表，且不再可翻页
        vm.selectFilter(MediaFilter.FAVORITES)
        state = vm.state.value
        assertTrue(state.photos.loaded)
        assertTrue(state.photos.isEmpty)
        assertFalse(state.photos.hasMore)
        assertFalse(state.photosLoading)

        // 重复选择当前筛选不触发查询
        val before = repo.queries.size
        vm.selectFilter(MediaFilter.FAVORITES)
        assertEquals(before, repo.queries.size)
    }

    @Test
    fun toggleFavoriteUpdatesStateAndRepository() {
        val repo = FakeRepository((1L..3L).map { sampleItem(it) })
        val vm = newViewModel(repo)
        vm.refresh()

        vm.toggleFavorite(2L)
        assertEquals(setOf(2L), repo.favorites.value)
        assertEquals(setOf(2L), vm.state.value.favorites)

        vm.toggleFavorite(2L)
        assertTrue(repo.favorites.value.isEmpty())
        assertTrue(vm.state.value.favorites.isEmpty())
    }

    @Test
    fun unfavoriteInFavoritesFilterRemovesItemAndAdvancesViewer() {
        val repo = FakeRepository((1L..3L).map { sampleItem(it) })
        repo.seedFavorites(setOf(1L, 2L, 3L))
        val vm = newViewModel(repo)
        vm.selectFilter(MediaFilter.FAVORITES)
        // 初始未加载，手动刷新
        vm.refresh()
        assertEquals(listOf(3L, 2L, 1L), vm.state.value.photos.items.map { it.id })

        vm.openViewer(ViewerOrigin.PHOTOS, 2L)
        vm.toggleFavorite(2L)

        var state = vm.state.value
        assertEquals(listOf(3L, 1L), state.photos.items.map { it.id })
        assertEquals(2, state.photos.nextOffset)
        assertEquals(1L, state.viewer?.itemId, "取消收藏后查看器顺延到下一项")
        assertEquals(setOf(1L, 3L), state.favorites)

        // 取消最后一项收藏：查看器关闭
        vm.openViewer(ViewerOrigin.PHOTOS, 1L)
        vm.toggleFavorite(1L)
        state = vm.state.value
        assertEquals(listOf(3L), state.photos.items.map { it.id })
        assertEquals(3L, state.viewer?.itemId)

        vm.toggleFavorite(3L)
        state = vm.state.value
        assertTrue(state.photos.items.isEmpty())
        assertNull(state.viewer, "列表清空后关闭查看器")
    }

    @Test
    fun unfavoriteOutsideFavoritesFilterKeepsItemInList() {
        val repo = FakeRepository((1L..3L).map { sampleItem(it) })
        repo.seedFavorites(setOf(2L))
        val vm = newViewModel(repo)
        vm.refresh()
        vm.openViewer(ViewerOrigin.PHOTOS, 2L)

        vm.toggleFavorite(2L)
        val state = vm.state.value
        assertEquals(listOf(3L, 2L, 1L), state.photos.items.map { it.id })
        assertEquals(2L, state.viewer?.itemId)
        assertTrue(state.favorites.isEmpty())
    }

    @Test
    fun onDeleteConfirmedRemovesItemsFavoritesAndSelectionThenReloadsAlbums() {
        val repo = FakeRepository((1L..3L).map { sampleItem(it) })
        repo.seedFavorites(setOf(2L, 3L))
        val vm = newViewModel(repo)
        vm.refresh()

        vm.startSelection(2L)
        vm.toggleSelection(3L)
        repo.deleteFromStore(setOf(2L))
        vm.onDeleteConfirmed(setOf(2L))

        val state = vm.state.value
        assertEquals(listOf(3L, 1L), state.photos.items.map { it.id })
        assertEquals(2, state.photos.nextOffset, "删除后回退 nextOffset 避免漏项")
        assertEquals(setOf(3L), state.favorites)
        assertEquals(setOf(3L), state.selection.selected)
        assertTrue(state.selection.active)
        assertTrue(repo.favorites.value == setOf(3L))
        assertEquals(2, state.totalCount, "删除后重新聚合相册")
        assertEquals(2, state.albums.sumOf { it.itemCount })
    }

    @Test
    fun deleteAdvancesViewerToNeighborOrCloses() {
        val repo = FakeRepository((1L..3L).map { sampleItem(it) })
        val vm = newViewModel(repo)
        vm.refresh()

        vm.openViewer(ViewerOrigin.PHOTOS, 2L)
        vm.onDeleteConfirmed(setOf(2L))
        assertEquals(1L, vm.state.value.viewer?.itemId, "删除当前项后顺延到原位置的下一个")

        vm.openViewer(ViewerOrigin.PHOTOS, 1L)
        vm.onDeleteConfirmed(setOf(1L, 3L))
        assertTrue(vm.state.value.photos.items.isEmpty())
        assertNull(vm.state.value.viewer)
    }

    @Test
    fun deleteWithEmptyIdsIsNoOp() {
        val repo = FakeRepository((1L..3L).map { sampleItem(it) })
        val vm = newViewModel(repo)
        vm.refresh()
        val before = vm.state.value
        vm.onDeleteConfirmed(emptySet())
        assertEquals(before, vm.state.value)
    }

    @Test
    fun albumOpenPagesSelectionAndClose() {
        val repo = FakeRepository(
            (1L..70L).map { sampleItem(it, bucketId = 100L, bucketName = "Camera") } +
                (71L..75L).map { sampleItem(it, bucketId = 200L, bucketName = "Screenshots") },
        )
        val vm = newViewModel(repo)
        vm.refresh()
        val camera = vm.state.value.albums.first { it.bucketId == 100L }

        vm.openAlbum(camera)
        var state = vm.state.value
        assertEquals(AlbumRoute(100L, "相机"), state.albumOpen)
        assertEquals(60, state.albumItems.items.size)
        assertFalse(state.albumLoading)
        assertTrue(repo.queries.last().bucketId == 100L)

        vm.loadMoreAlbum()
        state = vm.state.value
        assertEquals(70, state.albumItems.items.size)
        assertFalse(state.albumItems.hasMore)

        vm.startSelection(state.albumItems.items.first().id)
        vm.selectAll()
        assertEquals(70, vm.state.value.selection.count, "全选作用于相册内的列表")
        vm.selectAll()
        assertFalse(vm.state.value.selection.active, "再次点击全选取消全选")

        vm.startSelection(3L)
        vm.closeAlbum()
        state = vm.state.value
        assertNull(state.albumOpen)
        assertTrue(state.albumItems.items.isEmpty())
        assertFalse(state.albumLoading)
        assertFalse(state.selection.active)
    }

    @Test
    fun selectAllTogglesWithinPhotos() {
        val repo = FakeRepository((1L..4L).map { sampleItem(it) })
        val vm = newViewModel(repo)
        vm.refresh()

        vm.startSelection(4L)
        assertEquals(1, vm.state.value.selection.count)

        vm.selectAll()
        assertEquals(setOf(1L, 2L, 3L, 4L), vm.state.value.selection.selected)
        assertTrue(vm.state.value.selection.active)

        vm.selectAll()
        assertFalse(vm.state.value.selection.active)
        assertTrue(vm.state.value.selection.selected.isEmpty())

        vm.toggleSelection(1L)
        assertTrue(vm.state.value.selection.active)
        vm.toggleSelection(1L)
        assertFalse(vm.state.value.selection.active, "取消最后一项自动退出多选")
    }

    @Test
    fun openViewerClearsSelectionAndCloseViewerClearsRoute() {
        val repo = FakeRepository((1L..3L).map { sampleItem(it) })
        val vm = newViewModel(repo)
        vm.refresh()
        vm.startSelection(1L)

        vm.openViewer(ViewerOrigin.PHOTOS, 2L)
        assertEquals(ViewerRoute(ViewerOrigin.PHOTOS, 2L), vm.state.value.viewer)
        assertFalse(vm.state.value.selection.active)

        vm.closeViewer()
        assertNull(vm.state.value.viewer)
    }

    @Test
    fun setColumnsPersistsThroughPreferences() {
        val repo = FakeRepository((1L..3L).map { sampleItem(it) })
        val prefs = FakePreferences(initialColumns = 3)
        val vm = newViewModel(repo, prefs)
        assertEquals(GridColumns.THREE, vm.state.value.columns)

        vm.setColumns(GridColumns.FIVE)
        assertEquals(GridColumns.FIVE, vm.state.value.columns)
        assertEquals(listOf(5), prefs.saved)
        assertEquals(5, prefs.columns)

        // 重复设置同一密度不重复写偏好
        vm.setColumns(GridColumns.FIVE)
        assertEquals(listOf(5), prefs.saved)
    }

    @Test
    fun selectTabSwitchesAndClearsSelection() {
        val repo = FakeRepository((1L..3L).map { sampleItem(it) })
        val vm = newViewModel(repo)
        vm.refresh()
        vm.startSelection(1L)

        vm.selectTab(GalleryTab.ALBUMS)
        val state = vm.state.value
        assertEquals(GalleryTab.ALBUMS, state.tab)
        assertFalse(state.selection.active)
        assertTrue(state.albumsLoaded)
        assertEquals(1, state.albums.size)

        // 重复选择当前页签不做任何事
        val before = repo.queries.size
        vm.selectTab(GalleryTab.ALBUMS)
        assertEquals(before, repo.queries.size)
    }

    @Test
    fun albumLoadMorePagesAndRespectsOpenRoute() {
        val repo = FakeRepository(
            (1L..70L).map { sampleItem(it, bucketId = 100L, bucketName = "Camera") },
        )
        val vm = newViewModel(repo)
        vm.openAlbum(Album(bucketId = 100L, name = "相机", rawName = "Camera", itemCount = 70, coverId = 70L, coverIsVideo = false, latestDateSec = 1L))
        assertEquals(60, vm.state.value.albumItems.items.size)

        vm.closeAlbum()
        val queryCount = repo.queries.size
        vm.loadMoreAlbum()
        assertEquals(queryCount, repo.queries.size, "相册已关闭后不再加载更多")
    }

    @Test
    fun pageErrorsSurfaceAndLoadMoreCanRetry() {
        val repo = FakeRepository((1L..130L).map { sampleItem(it) })
        repo.failNextPage = true
        val vm = newViewModel(repo)
        vm.refresh()
        var state = vm.state.value
        assertEquals(GalleryViewModel.ERROR_LOAD_PHOTOS, state.error)
        assertFalse(state.photosLoading)
        assertFalse(state.photos.loaded)

        vm.consumeError()
        assertNull(vm.state.value.error)

        // 重新刷新成功
        vm.refresh()
        state = vm.state.value
        assertNull(state.error)
        assertEquals(60, state.photos.items.size)

        // 加载更多失败：保留已加载数据，可重试
        repo.failNextPage = true
        vm.loadMorePhotos()
        state = vm.state.value
        assertEquals(GalleryViewModel.ERROR_LOAD_MORE, state.error)
        assertEquals(60, state.photos.items.size)
        assertEquals(60, state.photos.nextOffset)
        assertFalse(state.photosLoading)
        assertTrue(state.photos.hasMore)

        vm.consumeError()
        vm.loadMorePhotos()
        state = vm.state.value
        assertEquals(120, state.photos.items.size)
        assertNull(state.error)
    }

    @Test
    fun albumsErrorSurfacesWithoutDroppingPhotos() {
        val repo = FakeRepository((1L..3L).map { sampleItem(it) })
        repo.failAlbums = true
        val vm = newViewModel(repo)
        vm.refresh()
        val state = vm.state.value
        assertEquals(GalleryViewModel.ERROR_LOAD_ALBUMS, state.error)
        assertTrue(state.albumsLoaded)
        assertTrue(state.albums.isEmpty())
        assertEquals(3, state.photos.items.size)

        repo.failAlbums = false
        vm.consumeError()
        vm.loadAlbums()
        assertEquals(1, vm.state.value.albums.size)
        assertNull(vm.state.value.error)
    }

    @Test
    fun setAlbumSortReordersInPlaceAndPersists() {
        val repo = FakeRepository(
            listOf(sampleItem(1, dateAddedSec = 50, bucketId = 1, bucketName = "Alpha")) +
                (1L..3L).map { sampleItem(100 + it, dateAddedSec = 10, bucketId = 2, bucketName = "Beta") },
        )
        val prefs = FakePreferences(initialAlbumSort = AlbumSort.RECENT)
        val vm = newViewModel(repo, prefs)
        vm.refresh()
        assertEquals(listOf(1L, 2L), vm.state.value.albums.map { it.bucketId }, "默认最近更新优先")

        val queriesBefore = repo.queries.size
        vm.setAlbumSort(AlbumSort.COUNT)
        assertEquals(listOf(2L, 1L), vm.state.value.albums.map { it.bucketId })
        assertEquals(AlbumSort.COUNT, vm.state.value.albumSort)
        assertEquals(listOf(AlbumSort.COUNT), prefs.savedAlbumSorts)
        assertEquals(queriesBefore, repo.queries.size, "切换排序不重新扫描媒体")

        // 重复设置同一排序不重复持久化
        vm.setAlbumSort(AlbumSort.COUNT)
        assertEquals(listOf(AlbumSort.COUNT), prefs.savedAlbumSorts)

        // 之后刷新相册仍按已选排序生成
        vm.loadAlbums()
        assertEquals(listOf(2L, 1L), vm.state.value.albums.map { it.bucketId })
    }

    @Test
    fun initialAlbumSortComesFromPreferences() {
        val repo = FakeRepository(
            listOf(sampleItem(1, dateAddedSec = 50, bucketId = 1, bucketName = "Alpha")) +
                (1L..3L).map { sampleItem(100 + it, dateAddedSec = 10, bucketId = 2, bucketName = "Beta") },
        )
        val vm = newViewModel(repo, FakePreferences(initialAlbumSort = AlbumSort.NAME))
        assertEquals(AlbumSort.NAME, vm.state.value.albumSort)
        vm.loadAlbums()
        assertEquals(listOf(1L, 2L), vm.state.value.albums.map { it.bucketId }, "Alpha 在 Beta 之前")
    }

    @Test
    fun applyShortcutNavigatesAndClearsTransientUi() {
        val repo = FakeRepository(
            listOf(
                sampleItem(1, isVideo = true),
                sampleItem(2, isVideo = false),
                sampleItem(3, isVideo = false),
            ),
        )
        val vm = newViewModel(repo)
        vm.refresh()
        vm.openViewer(ViewerOrigin.PHOTOS, 1)
        vm.startSelection(2)
        assertTrue(vm.state.value.selection.active)

        vm.applyShortcut(LauncherShortcut.ALBUMS)
        val toAlbums = vm.state.value
        assertEquals(GalleryTab.ALBUMS, toAlbums.tab)
        assertNull(toAlbums.viewer)
        assertFalse(toAlbums.selection.active)
        assertTrue(toAlbums.albumsLoaded)

        vm.applyShortcut(LauncherShortcut.VIDEOS)
        val toVideos = vm.state.value
        assertEquals(GalleryTab.PHOTOS, toVideos.tab)
        assertEquals(MediaFilter.VIDEOS, toVideos.filter)
        assertEquals(listOf(1L), toVideos.photos.items.map { it.id })

        vm.applyShortcut(LauncherShortcut.FAVORITES)
        assertEquals(MediaFilter.FAVORITES, vm.state.value.filter)
        assertEquals(emptyList(), vm.state.value.photos.items.map { it.id })
    }

    @Test
    fun launcherShortcutMapsOnlyKnownActions() {
        LauncherShortcut.entries.forEach { shortcut ->
            assertEquals(shortcut, LauncherShortcut.fromAction(shortcut.action))
        }
        assertNull(LauncherShortcut.fromAction("android.intent.action.MAIN"))
        assertNull(LauncherShortcut.fromAction("com.zenkit.gallery.action.UNKNOWN"))
        assertNull(LauncherShortcut.fromAction(null))
    }

    @Test
    fun canSystemDeleteFollowsSdkInt() {
        val repo = FakeRepository(emptyList())
        assertTrue(newViewModel(repo, sdkInt = 36).canSystemDelete)
        assertTrue(newViewModel(repo, sdkInt = 30).canSystemDelete)
        assertFalse(newViewModel(repo, sdkInt = 29).canSystemDelete)
        assertFalse(newViewModel(repo, sdkInt = 26).canSystemDelete)
    }
}
