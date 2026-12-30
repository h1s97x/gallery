package com.zenkit.gallery.ui

import com.zenkit.gallery.domain.GeoPoint
import com.zenkit.gallery.domain.LocationProvider
import com.zenkit.gallery.domain.MediaFingerprint
import com.zenkit.gallery.domain.MediaFingerprintProvider
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.PrivateEntry
import com.zenkit.gallery.domain.PrivateVault
import com.zenkit.gallery.domain.TrashEntry
import com.zenkit.gallery.domain.TrashStore
import com.zenkit.gallery.domain.VaultLockStore
import com.zenkit.gallery.sampleItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FakeTrashStore : TrashStore {
    val entries = mutableListOf<TrashEntry>()
    var snapshotCalls = 0
    var listCalls = 0
    val discarded = mutableListOf<List<String>>()
    val deleted = mutableListOf<Set<String>>()
    var restoreResult: Set<String>? = null
    var throwOnList = false
    var throwOnRestore = false

    override suspend fun snapshot(items: List<MediaItem>): List<String> {
        snapshotCalls++
        items.forEach { item ->
            entries += TrashEntry(
                id = "t-${item.id}",
                sourceId = item.id,
                displayName = item.displayName,
                mimeType = item.mimeType,
                isVideo = item.isVideo,
                width = item.width,
                height = item.height,
                durationMs = item.durationMs,
                sizeBytes = item.sizeBytes,
                deletedAtSec = 5_000L + item.id,
                relativePath = item.relativePath,
                dateTakenMs = item.dateTakenMs,
                dateAddedSec = item.dateAddedSec,
                dateModifiedSec = item.dateModifiedSec,
            )
        }
        return items.map { "t-${it.id}" }
    }

    override suspend fun discard(entryIds: List<String>) {
        discarded += entryIds
        entries.removeAll { it.id in entryIds }
    }

    override suspend fun list(): List<TrashEntry> {
        listCalls++
        if (throwOnList) throw IllegalStateException("trash list boom")
        return entries.sortedByDescending { it.deletedAtSec }
    }

    override suspend fun delete(entryIds: Set<String>) {
        deleted += entryIds
        entries.removeAll { it.id in entryIds }
    }

    override suspend fun restore(entryIds: Set<String>): Set<String> {
        if (throwOnRestore) throw IllegalStateException("trash restore boom")
        val result = restoreResult ?: entryIds.filter { id -> entries.any { it.id == id } }.toSet()
        entries.removeAll { it.id in result }
        return result
    }
}

private class FakeFingerprintProvider(
    private val result: Map<Long, MediaFingerprint>,
    var fail: Boolean = false,
) : MediaFingerprintProvider {
    var calls = 0
    var lastItems: List<MediaItem> = emptyList()

    override suspend fun fingerprints(items: List<MediaItem>): Map<Long, MediaFingerprint> {
        calls++
        lastItems = items
        if (fail) throw IllegalStateException("fingerprint boom")
        val ids = items.map { it.id }.toSet()
        return result.filterKeys { it in ids }
    }
}

private class FakePrivateVault : PrivateVault {
    val entries = mutableListOf<PrivateEntry>()
    val bytes = mutableMapOf<String, ByteArray>()
    var clearCacheCalls = 0
    var failAdd = false
    var throwOnRead = false
    var readResult: ByteArray? = null
    var playbackFile: File? = null
    var shareFile: File? = null
    var clearShareCacheCalls = 0
    var throwOnList = false
    var throwOnRestore = false

    override suspend fun list(): List<PrivateEntry> {
        if (throwOnList) throw IllegalStateException("vault list boom")
        return entries.toList()
    }

    override suspend fun add(items: List<MediaItem>): List<PrivateEntry> {
        if (failAdd) throw IllegalStateException("vault add boom")
        val added = items.map { item ->
            PrivateEntry(
                id = "p-${item.id}",
                sourceId = item.id,
                displayName = item.displayName,
                mimeType = item.mimeType,
                isVideo = item.isVideo,
                width = item.width,
                height = item.height,
                durationMs = item.durationMs,
                sizeBytes = item.sizeBytes,
                addedAtSec = 100L + item.id,
            )
        }
        entries += added
        return added
    }

    override suspend fun remove(entryIds: Set<String>) {
        entries.removeAll { it.id in entryIds }
    }

    var restoreResult: Set<String>? = null

    override suspend fun restore(entryIds: Set<String>): Set<String> {
        if (throwOnRestore) throw IllegalStateException("vault restore boom")
        val result = restoreResult ?: entryIds.filter { id -> entries.any { it.id == id } }.toSet()
        entries.removeAll { it.id in result }
        return result
    }

    override suspend fun readBytes(entry: PrivateEntry): ByteArray? {
        if (throwOnRead) throw IllegalStateException("read boom")
        return readResult ?: bytes[entry.id]
    }

    override suspend fun exportForPlayback(entry: PrivateEntry): File? = playbackFile

    override suspend fun exportForShare(entry: PrivateEntry): File? = shareFile ?: playbackFile

    override fun clearCache() {
        clearCacheCalls++
    }

    override fun clearShareCache() {
        clearShareCacheCalls++
    }
}

private class FakeVaultLockStore(
    var configured: Boolean = false,
    var pin: String? = null,
    var hidden: Boolean = false,
) : VaultLockStore {
    var savedPin: String? = null
    var hiddenSaved: Boolean? = null

    override fun isConfigured(): Boolean = configured

    override fun verifyPin(pin: String): Boolean = configured && this.pin == pin

    override fun savePin(pin: String) {
        savedPin = pin
        this.pin = pin
        configured = true
    }

    override fun isHiddenEntry(): Boolean = hidden

    override fun setHiddenEntry(hidden: Boolean) {
        hiddenSaved = hidden
        this.hidden = hidden
    }
}

private class FakeLocationProvider(private val points: Map<Long, GeoPoint>) : LocationProvider {
    var reads = 0
    var throwOnRead = false
    override suspend fun readLocations(items: List<MediaItem>): Map<Long, GeoPoint> {
        reads++
        if (throwOnRead) throw IllegalStateException("location boom")
        return points
    }
}

class GalleryViewModelRedesignTest {

    private fun runTest(block: suspend () -> Unit) {
        runBlocking { block() }
    }

    private fun newViewModel(
        repo: FakeRepository,
        prefs: FakePreferences = FakePreferences(),
        locations: LocationProvider? = null,
        trash: TrashStore? = null,
        vault: PrivateVault? = null,
        vaultLock: VaultLockStore? = null,
        fingerprints: MediaFingerprintProvider? = null,
        clockSec: () -> Long = { 1_000L },
        sdkInt: Int = 36,
    ): GalleryViewModel = GalleryViewModel(
        repository = repo,
        preferences = prefs,
        locationProvider = locations,
        trashStore = trash,
        privateVault = vault,
        vaultLockStore = vaultLock,
        fingerprintProvider = fingerprints,
        clockSec = clockSec,
        sdkInt = sdkInt,
        io = Dispatchers.Unconfined,
        scope = CoroutineScope(Dispatchers.Unconfined),
    )

    // ---------- 时间轴缩放 / 沉浸 / 日期视图 ----------

    @Test
    fun timelineScaleCyclesZoomsAndClampsAtEnds() = runTest {
        val vm = newViewModel(FakeRepository(emptyList()))
        assertEquals(com.zenkit.gallery.domain.TimelineScale.DAY, vm.state.value.timelineScale)

        vm.cycleTimelineScale()
        assertEquals(com.zenkit.gallery.domain.TimelineScale.MONTH, vm.state.value.timelineScale)
        vm.cycleTimelineScale()
        assertEquals(com.zenkit.gallery.domain.TimelineScale.YEAR, vm.state.value.timelineScale)
        vm.cycleTimelineScale()
        assertEquals(com.zenkit.gallery.domain.TimelineScale.DAY, vm.state.value.timelineScale)

        vm.zoomOutTimeline()
        assertEquals(com.zenkit.gallery.domain.TimelineScale.MONTH, vm.state.value.timelineScale)
        vm.zoomOutTimeline()
        assertEquals(com.zenkit.gallery.domain.TimelineScale.YEAR, vm.state.value.timelineScale)
        vm.zoomOutTimeline()
        assertEquals(com.zenkit.gallery.domain.TimelineScale.YEAR, vm.state.value.timelineScale, "年粒度不能再缩小")

        vm.zoomInTimeline()
        assertEquals(com.zenkit.gallery.domain.TimelineScale.MONTH, vm.state.value.timelineScale)
        vm.zoomInTimeline()
        assertEquals(com.zenkit.gallery.domain.TimelineScale.DAY, vm.state.value.timelineScale)
        vm.zoomInTimeline()
        assertEquals(com.zenkit.gallery.domain.TimelineScale.DAY, vm.state.value.timelineScale, "日粒度不能再放大")

        vm.setTimelineScale(com.zenkit.gallery.domain.TimelineScale.YEAR)
        assertEquals(com.zenkit.gallery.domain.TimelineScale.YEAR, vm.state.value.timelineScale)
    }

    @Test
    fun immersiveAndDateHeaderTogglesFlip() = runTest {
        val vm = newViewModel(FakeRepository(emptyList()))
        assertFalse(vm.state.value.immersive)
        assertTrue(vm.state.value.showDateHeaders)

        vm.toggleImmersive()
        assertTrue(vm.state.value.immersive)
        vm.toggleImmersive()
        assertFalse(vm.state.value.immersive)

        vm.toggleDateHeaders()
        assertFalse(vm.state.value.showDateHeaders)
        vm.toggleDateHeaders()
        assertTrue(vm.state.value.showDateHeaders)
    }

    // ---------- 多选 ----------

    @Test
    fun enterSelectionAndSelectIdsManageSelectionState() = runTest {
        val repo = FakeRepository((1L..4L).map { sampleItem(it) })
        val vm = newViewModel(repo)
        vm.refresh()

        vm.enterSelection()
        var selection = vm.state.value.selection
        assertTrue(selection.active)
        assertTrue(selection.isEmpty)

        vm.toggleSelection(1L)
        vm.toggleSelection(2L)
        vm.enterSelection()
        assertEquals(setOf(1L, 2L), vm.state.value.selection.selected, "已在多选模式时不重置已选项")

        vm.selectIds(listOf(3L, 4L))
        selection = vm.state.value.selection
        assertTrue(selection.active)
        assertEquals(setOf(3L, 4L), selection.selected)

        vm.selectIds(emptyList())
        assertFalse(vm.state.value.selection.active)

        vm.startSelection(1L)
        vm.clearSelection()
        assertFalse(vm.state.value.selection.active)
    }

    // ---------- 置顶顺序 ----------

    @Test
    fun movePinnedReordersPersistsAndIgnoresOutOfBounds() = runTest {
        val repo = FakeRepository(emptyList())
        val prefs = FakePreferences()
        val vm = newViewModel(repo, prefs)
        val default = com.zenkit.gallery.domain.PinnedAlbum.DEFAULT_ORDER
        assertEquals(default, vm.state.value.pinnedOrder)

        vm.movePinned(0, 1)
        val swapped = default.toMutableList().apply { add(1, removeAt(0)) }
        assertEquals(swapped, vm.state.value.pinnedOrder)
        assertEquals(1, prefs.savedPinnedOrders.size)
        assertEquals(swapped, prefs.savedPinnedOrders.single())

        vm.movePinned(0, -1)
        vm.movePinned(default.lastIndex, 1)
        vm.movePinned(-1, 1)
        vm.movePinned(default.size, -1)
        assertEquals(1, prefs.savedPinnedOrders.size, "越界移动不保存")
        assertEquals(swapped, prefs.savedPinnedOrders.single())

        // 偏好里的顺序在下次启动时生效
        val restored = newViewModel(repo, prefs)
        assertEquals(swapped, restored.state.value.pinnedOrder)
    }

    // ---------- 虚拟图集 / 地点图集 ----------

    @Test
    fun openVirtualAlbumIsNotPagedAndClosesCleanly() = runTest {
        val repo = FakeRepository((1L..3L).map { sampleItem(it) })
        val vm = newViewModel(repo)
        vm.refresh()
        val queryCount = repo.queries.size

        val virtualItems = listOf(sampleItem(2), sampleItem(3))
        vm.openVirtualAlbum("视频", virtualItems)
        var state = vm.state.value
        assertEquals(AlbumRoute(AlbumRoute.VIRTUAL_BUCKET_ID, "视频", virtual = true), state.albumOpen)
        assertEquals(2, state.albumItems.items.size)
        assertTrue(state.albumItems.loaded)
        assertFalse(state.albumItems.hasMore)
        assertFalse(state.albumLoading)

        vm.loadMoreAlbum()
        assertEquals(queryCount, repo.queries.size, "虚拟图集不分页，不发起查询")
        assertEquals(2, vm.state.value.albumItems.items.size)

        vm.startSelection(2L)
        vm.closeAlbum()
        state = vm.state.value
        assertNull(state.albumOpen)
        assertTrue(state.albumItems.items.isEmpty())
        assertFalse(state.selection.active)
    }

    @Test
    fun openLocationAlbumUsesLocationItemsAsVirtualAlbum() = runTest {
        val repo = FakeRepository((1L..3L).map { sampleItem(it) })
        val provider = FakeLocationProvider(mapOf(1L to GeoPoint(31.23, 121.47)))
        val vm = newViewModel(repo, locations = provider)
        vm.refresh()
        vm.openExtra(ExtraScreen.LOCATIONS)

        val album = vm.state.value.locationAlbums.single()
        vm.openLocationAlbum(album)
        val state = vm.state.value
        assertEquals(AlbumRoute(AlbumRoute.VIRTUAL_BUCKET_ID, album.name, virtual = true), state.albumOpen)
        assertEquals(listOf(1L), state.albumItems.items.map { it.id })
    }

    // ---------- 更多项目路由 ----------

    @Test
    fun openExtraRoutesAndLoadsEachScreen() = runTest {
        val repo = FakeRepository(
            listOf(sampleItem(1, sizeBytes = 30L * 1024 * 1024)) + (2L..3L).map { sampleItem(it) },
        )
        val trash = FakeTrashStore()
        val vault = FakePrivateVault()
        val provider = FakeLocationProvider(mapOf(1L to GeoPoint(31.23, 121.47)))
        val vm = newViewModel(repo, locations = provider, trash = trash, vault = vault)
        vm.refresh()

        vm.startSelection(1L)
        vm.openExtra(ExtraScreen.TRASH)
        assertEquals(ExtraScreen.TRASH, vm.state.value.extraScreen)
        assertFalse(vm.state.value.selection.active)
        assertTrue(vm.state.value.trashLoaded)

        vm.openExtra(ExtraScreen.CLEANUP)
        assertTrue(vm.state.value.cleanupLoaded)
        assertEquals(listOf(1L), vm.state.value.cleanup.bigFiles.map { it.id })

        vm.openExtra(ExtraScreen.LOCATIONS)
        assertTrue(vm.state.value.locationsLoaded)
        assertEquals(1, vm.state.value.locationAlbums.size)

        vm.openExtra(ExtraScreen.PRIVATE)
        assertTrue(vm.state.value.privateLoaded)

        vm.startPrivatePick()
        vm.closeExtra()
        assertNull(vm.state.value.extraScreen)
        assertFalse(vm.state.value.privatePicking)
        assertEquals(1, vault.clearCacheCalls, "关闭私密图集时清理播放缓存")
    }

    @Test
    fun openExtraWithoutStoresStillMarksScreensLoaded() = runTest {
        val repo = FakeRepository((1L..2L).map { sampleItem(it) })
        val vm = newViewModel(repo)
        vm.openExtra(ExtraScreen.TRASH)
        assertTrue(vm.state.value.trashLoaded)
        assertFalse(vm.state.value.trashLoading)
        vm.openExtra(ExtraScreen.PRIVATE)
        assertTrue(vm.state.value.privateLoaded)
        vm.openExtra(ExtraScreen.LOCATIONS)
        assertTrue(vm.state.value.locationsLoaded)
        assertTrue(vm.state.value.locationAlbums.isEmpty())
    }

    // ---------- 最近删除 ----------

    @Test
    fun trashSnapshotDiscardDeleteEmptyAndRestore() = runTest {
        val repo = FakeRepository((1L..3L).map { sampleItem(it) })
        val trash = FakeTrashStore()
        val vm = newViewModel(repo, trash = trash)
        vm.refresh()

        // 删除前快照 + 取消回滚
        assertEquals(listOf("t-2", "t-1"), vm.snapshotForTrash(setOf(1L, 2L)))
        assertEquals(2, trash.entries.size)
        assertEquals(emptyList(), vm.snapshotForTrash(emptySet()))
        assertEquals(1, trash.snapshotCalls)
        vm.discardTrashSnapshot(listOf("t-1"))
        assertEquals(listOf("t-1"), trash.discarded.single())
        assertEquals(listOf("t-2"), trash.entries.map { it.id })

        // 打开最近删除页读取列表
        vm.openExtra(ExtraScreen.TRASH)
        assertEquals(listOf("t-2"), vm.state.value.trash.map { it.id })
        assertTrue(vm.state.value.trashLoaded)

        // 恢复失败：条目保留，不触发刷新，提示失败
        trash.restoreResult = emptySet()
        val queriesBefore = repo.queries.size
        vm.restoreTrash(setOf("t-2"))
        assertEquals(listOf("t-2"), vm.state.value.trash.map { it.id })
        assertEquals(queriesBefore, repo.queries.size)
        assertEquals(GalleryViewModel.MSG_TRASH_RESTORE_FAILED, vm.state.value.message)
        vm.consumeMessage()
        assertNull(vm.state.value.message)

        // 恢复成功：刷新时间线与相册，提示结果
        trash.restoreResult = null
        vm.restoreTrash(setOf("t-2"))
        assertTrue(vm.state.value.trash.isEmpty())
        assertTrue(repo.queries.size > queriesBefore, "恢复成功后刷新时间线")
        assertEquals("已恢复 1 项到系统相册", vm.state.value.message)
        vm.consumeMessage()

        // 再次快照：永久删除 + 清空
        vm.snapshotForTrash(setOf(3L))
        vm.loadTrash()
        assertEquals(listOf("t-3"), vm.state.value.trash.map { it.id })
        vm.deleteTrash(setOf("t-3"))
        assertEquals(listOf(setOf("t-3")), trash.deleted)
        assertTrue(vm.state.value.trash.isEmpty())

        vm.snapshotForTrash(setOf(1L))
        vm.loadTrash()
        vm.emptyTrash()
        assertTrue(trash.entries.isEmpty())
        assertTrue(vm.state.value.trash.isEmpty())
    }

    @Test
    fun trashActionsAreNoOpWithoutStoreOrIds() = runTest {
        val repo = FakeRepository((1L..2L).map { sampleItem(it) })
        val vm = newViewModel(repo)
        vm.refresh()
        assertEquals(emptyList(), vm.snapshotForTrash(setOf(1L)))
        vm.discardTrashSnapshot(listOf("x"))
        vm.deleteTrash(setOf("x"))
        vm.restoreTrash(setOf("x"))
        vm.emptyTrash()
        vm.loadTrash()
        assertTrue(vm.state.value.trashLoaded)
        assertTrue(vm.state.value.trash.isEmpty())
    }

    // ---------- 清理建议 ----------

    @Test
    fun cleanupTabSwitchesAndClearsSelection() = runTest {
        val repo = FakeRepository((1L..2L).map { sampleItem(it) })
        val vm = newViewModel(repo)
        vm.refresh()
        vm.startSelection(1L)
        vm.setCleanupTab(com.zenkit.gallery.domain.CleanupTab.DUPLICATES)
        assertEquals(com.zenkit.gallery.domain.CleanupTab.DUPLICATES, vm.state.value.cleanupTab)
        assertFalse(vm.state.value.selection.active)
    }

    @Test
    fun cleanupRecomputesAfterDeleteAndHidesPrivateSources() = runTest {
        val big = sampleItem(1, sizeBytes = 30L * 1024 * 1024, bucketName = "Screenshots")
        val small = sampleItem(2, sizeBytes = 1024L)
        val repo = FakeRepository(listOf(big, small))
        val vault = FakePrivateVault()
        val vm = newViewModel(repo, vault = vault)
        vm.refresh()
        vm.openExtra(ExtraScreen.CLEANUP)
        assertEquals(listOf(1L), vm.state.value.cleanup.bigFiles.map { it.id })
        assertEquals(listOf(1L), vm.state.value.cleanup.screenshots.map { it.id })

        // 把大文件加入私密图集后，清理建议与总数同步剔除
        vm.addToPrivate(setOf(1L))
        assertTrue(vm.state.value.cleanup.bigFiles.isEmpty())
        assertTrue(vm.state.value.cleanup.screenshots.isEmpty())
        assertEquals(1, vm.state.value.totalCount)
        assertEquals(1, vm.state.value.albums.sumOf { it.itemCount })

        // 系统确认删除后，再移除私密条目也不会让已删媒体回到清理建议
        repo.deleteFromStore(setOf(1L))
        vm.onDeleteConfirmed(setOf(1L))
        vm.removePrivateEntries(setOf("p-1"))
        assertTrue(vm.state.value.cleanup.bigFiles.isEmpty())
        assertEquals(1, vm.state.value.totalCount)
    }

    // ---------- 地点 ----------

    @Test
    fun locationAlbumsAreLoadedAndFilteredByPrivateSources() = runTest {
        val repo = FakeRepository(
            listOf(
                sampleItem(1, dateAddedSec = 300),
                sampleItem(2, dateAddedSec = 200),
                sampleItem(3, dateAddedSec = 100),
            ),
        )
        val provider = FakeLocationProvider(
            mapOf(
                1L to GeoPoint(31.23, 121.47),
                2L to GeoPoint(31.234, 121.472),
                3L to GeoPoint(39.90, 116.40),
            ),
        )
        val vault = FakePrivateVault()
        val vm = newViewModel(repo, locations = provider, vault = vault)
        vm.refresh()
        vm.openExtra(ExtraScreen.LOCATIONS)
        val before = vm.state.value
        assertEquals(2, before.locationAlbums.size)
        assertEquals(listOf(1L, 2L), before.locationAlbums.first().items.map { it.id })
        assertEquals(1, provider.reads)

        // 移到私密图集后地点图集剔除隐藏项，空地点组整体消失
        vm.addToPrivate(setOf(3L))
        val after = vm.state.value
        assertEquals(1, after.locationAlbums.size)
        assertEquals(listOf(1L, 2L), after.locationAlbums.single().items.map { it.id })

        vm.addToPrivate(setOf(1L, 2L))
        assertTrue(vm.state.value.locationAlbums.isEmpty())
    }

    // ---------- 私密图集 ----------

    @Test
    fun privateAddHidesItemsAndRecomputesDerivedState() = runTest {
        val repo = FakeRepository((1L..3L).map { sampleItem(it, bucketId = 100L, bucketName = "Camera") })
        val vault = FakePrivateVault()
        val vm = newViewModel(repo, vault = vault)
        vm.refresh()
        vm.openExtra(ExtraScreen.PRIVATE)
        vm.startPrivatePick()
        vm.toggleSelection(1L)
        assertTrue(vm.state.value.privatePicking)

        val added = vm.addToPrivate(setOf(1L, 2L))
        assertEquals(setOf(1L, 2L), added)
        val state = vm.state.value
        assertEquals(2, state.privateEntries.size)
        assertEquals(setOf(1L, 2L), state.privateSourceIds)
        assertFalse(state.privatePicking, "加入成功后自动退出选择模式")
        assertFalse(state.selection.active)
        assertTrue(state.privateLoaded)

        assertEquals(1, state.totalCount)
        assertEquals(1, state.albums.sumOf { it.itemCount })
        assertEquals(listOf(3L), state.visiblePhotos.map { it.id }, "1、2 号已隐藏，只剩 3 号可见")
        assertEquals(listOf(3L), state.visibleAllItems.map { it.id })
    }

    @Test
    fun privateAddFailureLeavesStateUntouched() = runTest {
        val repo = FakeRepository((1L..2L).map { sampleItem(it) })
        val vault = FakePrivateVault().apply { failAdd = true }
        val vm = newViewModel(repo, vault = vault)
        vm.refresh()
        val before = vm.state.value

        assertEquals(emptySet(), vm.addToPrivate(setOf(1L)))
        val after = vm.state.value
        assertTrue(after.privateSourceIds.isEmpty())
        assertTrue(after.privateEntries.isEmpty())
        assertEquals(before.totalCount, after.totalCount)
        assertEquals(emptySet(), vm.addToPrivate(emptySet()))
    }

    @Test
    fun privateAddWithoutVaultOrItemsReturnsEmpty() = runTest {
        val repo = FakeRepository((1L..2L).map { sampleItem(it) })
        val noVault = newViewModel(repo)
        assertEquals(emptySet(), noVault.addToPrivate(setOf(1L)))

        val vault = FakePrivateVault()
        val vm = newViewModel(repo, vault = vault)
        vm.refresh()
        assertEquals(emptySet(), vm.addToPrivate(setOf(999L)), "未知 id 不触发加密存储")
        assertTrue(vault.entries.isEmpty())
    }

    @Test
    fun privateRemoveRestoresVisibilityAndReloadsLocations() = runTest {
        val repo = FakeRepository(listOf(sampleItem(1, dateAddedSec = 300), sampleItem(2, dateAddedSec = 200)))
        val provider = FakeLocationProvider(
            mapOf(
                1L to GeoPoint(31.23, 121.47),
                2L to GeoPoint(31.23, 121.47),
            ),
        )
        val vault = FakePrivateVault()
        val vm = newViewModel(repo, locations = provider, vault = vault)
        vm.refresh()
        vm.openExtra(ExtraScreen.LOCATIONS)
        assertEquals(2, vm.state.value.locationAlbums.single().itemCount)

        vm.addToPrivate(setOf(1L))
        assertEquals(1, vm.state.value.locationAlbums.single().itemCount)
        assertEquals(2L, vm.state.value.locationAlbums.single().coverId)
        assertEquals(1, vm.state.value.totalCount)

        vm.removePrivateEntries(setOf("p-1"))
        val state = vm.state.value
        assertTrue(state.privateEntries.isEmpty())
        assertTrue(state.privateSourceIds.isEmpty())
        assertEquals(2, state.totalCount)
        assertEquals(2, state.albums.sumOf { it.itemCount })
        assertEquals(2, state.locationAlbums.single().itemCount, "移出私密后重新读取地点并恢复该项")
        assertEquals(2, provider.reads)
    }

    @Test
    fun privateRestoreExportsEntryClearsHiddenAndReloads() = runTest {
        val repo = FakeRepository(listOf(sampleItem(1, dateAddedSec = 300), sampleItem(2, dateAddedSec = 200)))
        val provider = FakeLocationProvider(
            mapOf(1L to GeoPoint(31.23, 121.47), 2L to GeoPoint(31.23, 121.47)),
        )
        val vault = FakePrivateVault()
        val vm = newViewModel(repo, locations = provider, vault = vault)
        vm.refresh()
        vm.openExtra(ExtraScreen.LOCATIONS)
        assertEquals(2, vm.state.value.locationAlbums.single().itemCount)
        vm.addToPrivate(setOf(1L))
        assertEquals(setOf(1L), vm.state.value.privateSourceIds)
        assertEquals(1, vm.state.value.locationAlbums.single().itemCount)
        val readsBefore = provider.reads
        val queriesBefore = repo.queries.size

        vm.restorePrivateEntries(setOf("p-1"))
        val state = vm.state.value
        assertTrue(state.privateEntries.isEmpty())
        assertTrue(state.privateSourceIds.isEmpty())
        assertEquals("已移出 1 项到系统相册", state.message)
        assertEquals(2, state.totalCount)
        assertEquals(2, state.albums.sumOf { it.itemCount })
        assertTrue(repo.queries.size > queriesBefore, "移出成功后刷新时间线")
        assertEquals(readsBefore + 1, provider.reads, "地点页已加载时重新读取地点")
        assertEquals(2, state.locationAlbums.single().itemCount, "地点分组随刷新结果恢复")
        vm.consumeMessage()
        assertNull(vm.state.value.message)
    }

    @Test
    fun privateRestorePartialFailureKeepsRemainingEntryHidden() = runTest {
        val repo = FakeRepository((1L..3L).map { sampleItem(it) })
        val vault = FakePrivateVault()
        val vm = newViewModel(repo, vault = vault)
        vm.refresh()
        vm.addToPrivate(setOf(1L, 2L))
        assertEquals(setOf(1L, 2L), vm.state.value.privateSourceIds)

        vault.restoreResult = setOf("p-1")
        vm.restorePrivateEntries(setOf("p-1", "p-2"))
        val state = vm.state.value
        assertEquals(listOf("p-2"), state.privateEntries.map { it.id })
        assertEquals(setOf(2L), state.privateSourceIds)
        assertEquals("已移出 1 项到系统相册，1 项失败", state.message)
        assertEquals(2, state.totalCount)

        // 全部失败：保留条目并提示失败
        vault.restoreResult = emptySet()
        vm.restorePrivateEntries(setOf("p-2"))
        assertEquals(listOf("p-2"), vm.state.value.privateEntries.map { it.id })
        assertEquals(GalleryViewModel.MSG_PRIVATE_RESTORE_FAILED, vm.state.value.message)
    }

    @Test
    fun privateRestoreNoOpWithoutVaultEmptyOrUnknown() = runTest {
        val repo = FakeRepository((1L..2L).map { sampleItem(it) })
        val vault = FakePrivateVault()
        val vm = newViewModel(repo, vault = vault)
        vm.refresh()
        vm.restorePrivateEntries(emptySet())
        vm.restorePrivateEntries(setOf("missing"))
        assertEquals(GalleryViewModel.MSG_PRIVATE_RESTORE_FAILED, vm.state.value.message)
        assertTrue(vault.entries.isEmpty())

        val noVault = newViewModel(repo)
        noVault.restorePrivateEntries(setOf("p-1"))
        assertNull(noVault.state.value.message)
    }

    @Test
    fun privateRestoreSelectedHandlesEmptyAndUpdatesBatchMessage() = runTest {
        val repo = FakeRepository((1L..4L).map { sampleItem(it) })
        val vault = FakePrivateVault()
        val vm = newViewModel(repo, vault = vault)
        vm.refresh()
        vm.addToPrivate(setOf(1L, 2L, 3L))
        val entryIds = vm.state.value.privateEntries.map { it.id }.toSet()
        assertEquals(setOf("p-1", "p-2", "p-3"), entryIds)

        // 空选为空操作，不调用存储
        vm.restoreSelectedPrivate()
        assertTrue(vm.state.value.privateEntries.size == 3)
        assertNull(vm.state.value.message)

        // 切换选择与全选 / 取消全选
        vm.togglePrivateSelection("p-1")
        vm.togglePrivateSelection("p-2")
        assertEquals(setOf("p-1", "p-2"), vm.state.value.privateSelectedIds)
        vm.togglePrivateSelection("missing")
        assertEquals(setOf("p-1", "p-2"), vm.state.value.privateSelectedIds)
        vm.toggleSelectAllPrivate()
        assertEquals(entryIds, vm.state.value.privateSelectedIds)
        vm.toggleSelectAllPrivate()
        assertTrue(vm.state.value.privateSelectedIds.isEmpty())

        // 部分失败批量移出：成功项移除，失败项保留且取消选择，提示汇总
        vm.togglePrivateSelection("p-1")
        vm.togglePrivateSelection("p-2")
        vault.restoreResult = setOf("p-1")
        vm.restoreSelectedPrivate()
        val partial = vm.state.value
        assertEquals(setOf("p-2", "p-3"), partial.privateEntries.map { it.id }.toSet())
        assertEquals(setOf(2L, 3L), partial.privateSourceIds)
        assertTrue(partial.privateSelectedIds.isEmpty())
        assertEquals("已移出 1 项到系统相册，1 项失败", partial.message)
        vm.consumeMessage()

        // 全部成功批量移出
        vault.restoreResult = null
        vm.togglePrivateSelection("p-2")
        vm.togglePrivateSelection("p-3")
        vm.restoreSelectedPrivate()
        val done = vm.state.value
        assertTrue(done.privateEntries.isEmpty())
        assertTrue(done.privateSourceIds.isEmpty())
        assertEquals("已移出 2 项到系统相册", done.message)
        assertEquals(4, done.totalCount)
    }

    @Test
    fun privateSelectionClearedOnCloseRemoveAndPrunedOnReload() = runTest {
        val repo = FakeRepository((1L..3L).map { sampleItem(it) })
        val vault = FakePrivateVault()
        val vm = newViewModel(repo, vault = vault)
        vm.refresh()
        vm.addToPrivate(setOf(1L, 2L))
        vm.togglePrivateSelection("p-1")
        vm.togglePrivateSelection("p-2")

        // 永久删除其中一个条目后，选择集中剔除该条目
        vm.removePrivateEntries(setOf("p-1"))
        assertEquals(setOf("p-2"), vm.state.value.privateSelectedIds)
        vm.closeExtra()
        assertTrue(vm.state.value.privateSelectedIds.isEmpty())

        // 重新加载后不存在的条目从选择集剔除
        vm.togglePrivateSelection("p-2")
        vm.openExtra(ExtraScreen.PRIVATE)
        assertEquals(setOf("p-2"), vm.state.value.privateSelectedIds)
        vm.clearPrivateSelection()
        assertTrue(vm.state.value.privateSelectedIds.isEmpty())
    }

    @Test
    fun privateRemoveUnknownEntryDoesNotCrash() = runTest {
        val repo = FakeRepository((1L..2L).map { sampleItem(it) })
        val vault = FakePrivateVault()
        val vm = newViewModel(repo, vault = vault)
        vm.refresh()
        vm.removePrivateEntries(setOf("missing"))
        assertTrue(vm.state.value.privateEntries.isEmpty())
        // 无 vault 时移除是空操作
        val noVault = newViewModel(repo)
        noVault.removePrivateEntries(setOf("p-1"))
        assertTrue(noVault.state.value.privateEntries.isEmpty())
    }

    @Test
    fun initLoadsPrivateEntriesAndHidesTheirSources() = runTest {
        val repo = FakeRepository((1L..5L).map { sampleItem(it) })
        val vault = FakePrivateVault().apply {
            entries += PrivateEntry(
                id = "p-5",
                sourceId = 5L,
                displayName = "IMG_5.jpg",
                mimeType = "image/jpeg",
                isVideo = false,
                width = 4000,
                height = 3000,
                durationMs = 0L,
                sizeBytes = 5120L,
                addedAtSec = 10L,
            )
        }
        val vm = newViewModel(repo, vault = vault)
        assertTrue(vm.state.value.privateLoaded)
        assertEquals(setOf(5L), vm.state.value.privateSourceIds)

        vm.refresh()
        assertEquals(4, vm.state.value.totalCount)
        assertEquals(4, vm.state.value.albums.sumOf { it.itemCount })
        assertEquals(listOf(4L, 3L, 2L, 1L), vm.state.value.visiblePhotos.map { it.id })
    }

    @Test
    fun loadPrivateRefreshesEntriesAndReadPlaybackDelegates() = runTest {
        val repo = FakeRepository((1L..3L).map { sampleItem(it) })
        val vault = FakePrivateVault()
        val vm = newViewModel(repo, vault = vault)
        vm.refresh()
        vm.addToPrivate(setOf(1L))

        // 模拟另一处写入后重新进入私密图集页
        val refreshed = newViewModel(repo, vault = vault)
        refreshed.loadPrivate()
        assertEquals(setOf(1L), refreshed.state.value.privateSourceIds)
        assertEquals(1, refreshed.state.value.privateEntries.size)

        val entry = refreshed.state.value.privateEntries.single()
        vault.readResult = byteArrayOf(1, 2, 3)
        assertContentEquals(byteArrayOf(1, 2, 3), refreshed.readPrivateBytes(entry))

        vault.throwOnRead = true
        assertNull(refreshed.readPrivateBytes(entry), "解密失败返回 null 而不抛出")

        vault.playbackFile = File("player-cache.mp4")
        assertEquals(File("player-cache.mp4"), refreshed.exportPrivateForPlayback(entry))

        val noVault = newViewModel(repo)
        assertNull(noVault.readPrivateBytes(entry))
        assertNull(noVault.exportPrivateForPlayback(entry))
    }

    @Test
    fun privatePickModeTogglesAndCloses() = runTest {
        val repo = FakeRepository((1L..2L).map { sampleItem(it) })
        val vault = FakePrivateVault()
        val vm = newViewModel(repo, vault = vault)
        vm.refresh()
        vm.openExtra(ExtraScreen.PRIVATE)

        vm.startSelection(1L)
        vm.startPrivatePick()
        assertTrue(vm.state.value.privatePicking)
        assertFalse(vm.state.value.selection.active)

        vm.startSelection(2L)
        vm.cancelPrivatePick()
        assertFalse(vm.state.value.privatePicking)
        assertFalse(vm.state.value.selection.active)
    }

    @Test
    fun loadFailuresForCleanupLocationsAndAlbumsSurfaceErrors() = runTest {
        val repo = FakeRepository((1L..70L).map { sampleItem(it, bucketId = 100L, bucketName = "Camera") })
        val provider = FakeLocationProvider(emptyMap())
        val vm = newViewModel(repo, locations = provider)
        vm.refresh()

        repo.failAlbums = true
        vm.openExtra(ExtraScreen.CLEANUP)
        var state = vm.state.value
        assertEquals(GalleryViewModel.ERROR_LOAD_ALBUMS, state.error)
        assertTrue(state.cleanupLoaded)
        assertFalse(state.cleanupLoading)
        vm.consumeError()

        vm.openExtra(ExtraScreen.LOCATIONS)
        state = vm.state.value
        assertEquals(GalleryViewModel.ERROR_LOAD_ALBUMS, state.error)
        assertTrue(state.locationsLoaded)
        assertFalse(state.locationsLoading)
        assertEquals(0, provider.reads, "媒体扫描失败时不读取地点")
        vm.consumeError()
        repo.failAlbums = false

        val album = vm.state.value.albums.single()
        repo.failNextPage = true
        vm.openAlbum(album)
        state = vm.state.value
        assertEquals(GalleryViewModel.ERROR_LOAD_PHOTOS, state.error)
        assertFalse(state.albumLoading)
        assertTrue(state.albumItems.items.isEmpty())
        vm.consumeError()

        vm.openAlbum(album)
        assertEquals(60, vm.state.value.albumItems.items.size)
        repo.failNextPage = true
        vm.loadMoreAlbum()
        state = vm.state.value
        assertEquals(GalleryViewModel.ERROR_LOAD_MORE, state.error)
        assertFalse(state.albumLoading)
        assertEquals(60, state.albumItems.items.size)
        vm.consumeError()

        vm.loadMoreAlbum()
        state = vm.state.value
        assertEquals(70, state.albumItems.items.size)
        assertNull(state.error)
    }

    @Test
    fun storeAndProviderFailuresFallBackGracefully() = runTest {
        val repo = FakeRepository((1L..3L).map { sampleItem(it) })
        val trash = FakeTrashStore()
        val provider = FakeLocationProvider(mapOf(1L to GeoPoint(31.23, 121.47)))
        trash.throwOnList = true
        val vm = newViewModel(repo, locations = provider, trash = trash)
        vm.refresh()
        vm.openExtra(ExtraScreen.TRASH)
        var state = vm.state.value
        assertTrue(state.trashLoaded)
        assertFalse(state.trashLoading)
        assertTrue(state.trash.isEmpty())

        trash.throwOnList = false
        vm.snapshotForTrash(setOf(1L, 2L))
        vm.loadTrash()
        assertEquals(listOf("t-2", "t-1"), vm.state.value.trash.map { it.id })

        trash.throwOnRestore = true
        vm.restoreTrash(setOf("t-1"))
        assertEquals(GalleryViewModel.MSG_TRASH_RESTORE_FAILED, vm.state.value.message)
        assertEquals(listOf("t-2", "t-1"), vm.state.value.trash.map { it.id })
        vm.consumeMessage()

        trash.throwOnRestore = false
        trash.restoreResult = setOf("t-1")
        vm.restoreTrash(setOf("t-1", "t-2"))
        assertEquals("已恢复 1 项到系统相册，1 项失败", vm.state.value.message)
        assertEquals(listOf("t-2"), vm.state.value.trash.map { it.id })
        vm.consumeMessage()
        trash.restoreResult = null

        provider.throwOnRead = true
        vm.openExtra(ExtraScreen.LOCATIONS)
        state = vm.state.value
        assertTrue(state.locationsLoaded)
        assertFalse(state.locationsLoading)
        assertTrue(state.locationAlbums.isEmpty())
        assertEquals(1, provider.reads)

        val vault = FakePrivateVault()
        val vm2 = newViewModel(repo, vault = vault)
        vm2.refresh()
        vm2.addToPrivate(setOf(1L, 2L))
        vault.throwOnList = true
        vm2.loadPrivate()
        state = vm2.state.value
        assertTrue(state.privateLoaded)
        assertFalse(state.privateLoading)
        assertEquals(setOf("p-1", "p-2"), state.privateEntries.map { it.id }.toSet())

        vm2.removePrivateEntries(setOf("p-1"))
        assertEquals(listOf("p-2"), vm2.state.value.privateEntries.map { it.id })
        assertEquals(setOf(2L), vm2.state.value.privateSourceIds)

        vm2.restorePrivateEntries(setOf("p-2"))
        state = vm2.state.value
        assertEquals("已移出 1 项到系统相册", state.message)
        assertTrue(state.privateEntries.isEmpty())
        assertTrue(state.privateSourceIds.isEmpty())
        vm2.consumeMessage()

        vault.throwOnList = false
        vm2.addToPrivate(setOf(3L))
        vault.throwOnRestore = true
        vm2.restorePrivateEntries(setOf("p-3"))
        state = vm2.state.value
        assertEquals(GalleryViewModel.MSG_PRIVATE_RESTORE_FAILED, state.message)
        assertEquals(listOf("p-3"), state.privateEntries.map { it.id })
        assertEquals(setOf(3L), state.privateSourceIds)
    }

    @Test
    fun deleteConfirmedMaintainsCleanupLocationsAlbumViewerAndTrash() = runTest {
        val repo = FakeRepository(
            listOf(
                sampleItem(1, dateAddedSec = 300, sizeBytes = 30L * 1024 * 1024, bucketId = 100L, bucketName = "Camera"),
                sampleItem(2, dateAddedSec = 200, bucketId = 100L, bucketName = "Camera"),
                sampleItem(3, dateAddedSec = 100, bucketId = 100L, bucketName = "Camera"),
            ),
        )
        val provider = FakeLocationProvider(
            mapOf(
                1L to GeoPoint(31.23, 121.47),
                2L to GeoPoint(31.23, 121.47),
                3L to GeoPoint(39.90, 116.40),
            ),
        )
        val trash = FakeTrashStore()
        val vm = newViewModel(repo, locations = provider, trash = trash)
        vm.refresh()
        vm.openExtra(ExtraScreen.CLEANUP)
        assertEquals(listOf(1L), vm.state.value.cleanup.bigFiles.map { it.id })
        vm.openExtra(ExtraScreen.LOCATIONS)
        assertEquals(2, vm.state.value.locationAlbums.size)
        vm.openAlbum(vm.state.value.albums.single())
        vm.openViewer(ViewerOrigin.ALBUM, 2L)
        vm.snapshotForTrash(setOf(3L))
        vm.openExtra(ExtraScreen.TRASH)
        assertEquals(listOf("t-3"), vm.state.value.trash.map { it.id })

        repo.deleteFromStore(setOf(2L))
        vm.onDeleteConfirmed(setOf(2L))
        var state = vm.state.value
        assertEquals(3L, state.viewer?.itemId, "相册查看器删除后顺延到相邻项")
        assertEquals(listOf(1L), state.cleanup.bigFiles.map { it.id })
        assertEquals(2, state.locationAlbums.size)
        val sameCity = state.locationAlbums.first { album -> album.items.any { it.id == 1L } }
        assertEquals(listOf(1L), sameCity.items.map { it.id })
        assertEquals(1, sameCity.itemCount)
        assertEquals(2, state.totalCount)
        assertEquals(listOf("t-3"), state.trash.map { it.id })

        repo.deleteFromStore(setOf(3L))
        vm.onDeleteConfirmed(setOf(3L))
        state = vm.state.value
        assertEquals(1L, state.viewer?.itemId)
        assertEquals(1, state.locationAlbums.size)
        assertEquals(1, state.totalCount)
        assertEquals(listOf("t-3"), state.trash.map { it.id }, "已加载最近删除时删除后重新读取")

        assertEquals(state.photos.items, GalleryViewModel.itemsFor(state, ViewerOrigin.PHOTOS))
        assertEquals(state.albumItems.items, GalleryViewModel.itemsFor(state, ViewerOrigin.ALBUM))
    }

    // ---------- 私密图集密码锁 / 退后台自动上锁 / 隐藏入口 ----------

    @Test
    fun vaultLockFirstEntryRequiresSetupThenUnlocks() = runTest {
        val repo = FakeRepository(listOf(sampleItem(1)))
        val vault = FakePrivateVault()
        val lock = FakeVaultLockStore()
        val vm = newViewModel(repo, vault = vault, vaultLock = lock)
        assertFalse(vm.state.value.vaultConfigured)
        vm.openExtra(ExtraScreen.PRIVATE)
        assertFalse(vm.state.value.vaultConfigured)
        val state = vm.state.value
        assertFalse(state.vaultLocked)

        assertFalse(vm.setupVaultPin("12"), "过短密码不保存")
        assertNull(lock.savedPin)
        assertTrue(vm.setupVaultPin("2468"))
        assertEquals("2468", lock.savedPin)
        val after = vm.state.value
        assertTrue(after.vaultConfigured)
        assertFalse(after.vaultLocked)
        assertTrue(after.privateLoaded)

        vm.closeExtra()
        assertTrue(vm.state.value.vaultLocked)
        vm.openExtra(ExtraScreen.PRIVATE)
        assertTrue(vm.state.value.vaultLocked, "重新进入必须重新解锁")
        assertTrue(vm.state.value.privateEntries.isEmpty() || vm.state.value.vaultLocked)
    }

    @Test
    fun vaultUnlockWrongPinCountsDownAndCorrectPinUnlocks() = runTest {
        val repo = FakeRepository(listOf(sampleItem(1)))
        val lock = FakeVaultLockStore(configured = true, pin = "1357")
        val vault = FakePrivateVault()
        var now = 1_000L
        val vm = newViewModel(repo, vault = vault, vaultLock = lock, clockSec = { now })
        vm.openExtra(ExtraScreen.PRIVATE)
        assertTrue(vm.state.value.vaultLocked)

        vm.unlockVault("0000")
        assertTrue(vm.state.value.vaultLocked)
        assertEquals(1, vm.state.value.vaultFailedAttempts)
        vm.unlockVault("1111")
        assertEquals(2, vm.state.value.vaultFailedAttempts)

        vm.unlockVault("1357")
        val state = vm.state.value
        assertFalse(state.vaultLocked)
        assertEquals(0, state.vaultFailedAttempts)
        assertEquals(0L, state.vaultLockoutUntilSec)
    }

    @Test
    fun vaultLockoutAfterFiveWrongPinsBlocksCorrectPinUntilExpiry() = runTest {
        val repo = FakeRepository(listOf(sampleItem(1)))
        val lock = FakeVaultLockStore(configured = true, pin = "1357")
        var now = 2_000L
        val vm = newViewModel(repo, vaultLock = lock, clockSec = { now })
        vm.openExtra(ExtraScreen.PRIVATE)
        repeat(5) { vm.unlockVault("0000") }
        assertTrue(vm.state.value.vaultLocked)
        assertEquals(0, vm.state.value.vaultFailedAttempts)
        assertEquals(2_030L, vm.state.value.vaultLockoutUntilSec)

        vm.unlockVault("1357")
        assertTrue(vm.state.value.vaultLocked, "限时锁定期间正确密码也不放行")
        assertEquals(2_030L, vm.state.value.vaultLockoutUntilSec)

        now = 2_030L
        vm.unlockVault("1357")
        assertFalse(vm.state.value.vaultLocked)
        assertEquals(0L, vm.state.value.vaultLockoutUntilSec)
    }

    @Test
    fun vaultLocksOnBackgroundCloseAndManualLockClearingCache() = runTest {
        val repo = FakeRepository(listOf(sampleItem(1)))
        val lock = FakeVaultLockStore(configured = true, pin = "1357")
        val vault = FakePrivateVault()
        val vm = newViewModel(repo, vault = vault, vaultLock = lock)
        vm.openExtra(ExtraScreen.PRIVATE)
        vm.unlockVault("1357")
        assertFalse(vm.state.value.vaultLocked)
        vm.startPrivatePick()
        assertTrue(vm.state.value.privatePicking)

        vm.onAppBackgrounded()
        assertTrue(vm.state.value.vaultLocked)
        assertFalse(vm.state.value.privatePicking)
        assertEquals(1, vault.clearCacheCalls)

        vm.unlockVault("1357")
        vm.lockVault()
        assertTrue(vm.state.value.vaultLocked)
        assertTrue(vault.clearCacheCalls >= 2)

        vm.unlockVaultWithBiometric()
        assertFalse(vm.state.value.vaultLocked)
        vm.unlockVaultWithBiometric()
        assertFalse(vm.state.value.vaultLocked)
    }

    @Test
    fun privateShareExportForwardsFileAndClearsShareCache() = runTest {
        val repo = FakeRepository(listOf(sampleItem(1)))
        val vault = FakePrivateVault()
        val exported = File("cache/private_share/p-1/photo.jpg")
        vault.shareFile = exported
        val vm = newViewModel(repo, vault = vault)
        val entry = PrivateEntry(
            id = "p-1",
            sourceId = 1,
            displayName = "photo.jpg",
            mimeType = "image/jpeg",
            isVideo = false,
            width = 10,
            height = 10,
            durationMs = 0,
            sizeBytes = 10,
            addedAtSec = 1,
        )
        assertEquals(exported, vm.exportPrivateForShare(entry))
        vm.clearPrivateShareCache()
        assertEquals(1, vault.clearShareCacheCalls)
        assertEquals(null, newViewModel(repo).exportPrivateForShare(entry))
    }

    @Test
    fun trashStartupSweepListsOnceAndSurvivesFailure() = runTest {
        val repo = FakeRepository(listOf(sampleItem(1)))
        val trash = FakeTrashStore()
        newViewModel(repo, trash = trash)
        assertEquals(1, trash.listCalls)

        val failing = FakeTrashStore().apply { throwOnList = true }
        val vm = newViewModel(repo, trash = failing)
        assertEquals(1, failing.listCalls)
        assertEquals(null, vm.state.value.message)
    }

    @Test
    fun trashSelectionBatchRestoreDeleteAndClosePrune() = runTest {
        val repo = FakeRepository(listOf(sampleItem(1), sampleItem(2), sampleItem(3)))
        val trash = FakeTrashStore()
        val vm = newViewModel(repo, trash = trash)
        vm.refresh()
        vm.snapshotForTrash(setOf(1L, 2L, 3L))
        vm.openExtra(ExtraScreen.TRASH)
        assertEquals(listOf("t-3", "t-2", "t-1"), vm.state.value.trash.map { it.id })

        vm.toggleTrashSelection("t-1")
        vm.toggleTrashSelection("t-3")
        assertEquals(setOf("t-1", "t-3"), vm.state.value.trashSelectedIds)
        vm.toggleTrashSelection("t-1")
        assertEquals(setOf("t-3"), vm.state.value.trashSelectedIds)

        vm.toggleSelectAllTrash()
        assertEquals(setOf("t-1", "t-2", "t-3"), vm.state.value.trashSelectedIds)
        vm.toggleSelectAllTrash()
        assertTrue(vm.state.value.trashSelectedIds.isEmpty())

        vm.toggleTrashSelection("t-1")
        vm.toggleTrashSelection("t-3")
        vm.restoreSelectedTrash()
        assertEquals("已恢复 2 项到系统相册", vm.state.value.message)
        assertEquals(listOf("t-2"), vm.state.value.trash.map { it.id })
        assertTrue(vm.state.value.trashSelectedIds.isEmpty())
        vm.consumeMessage()

        vm.toggleTrashSelection("t-2")
        vm.toggleTrashSelection("ghost")
        vm.loadTrash()
        assertEquals(setOf("t-2"), vm.state.value.trashSelectedIds)

        vm.closeExtra()
        assertTrue(vm.state.value.trashSelectedIds.isEmpty())

        vm.toggleTrashSelection("t-2")
        vm.deleteSelectedTrash()
        assertTrue(vm.state.value.trash.isEmpty())
        assertTrue(vm.state.value.trashSelectedIds.isEmpty())
        assertEquals(setOf(setOf("t-2")), trash.deleted.toSet())
    }

    @Test
    fun vaultHiddenEntryPersistsAndBiometricUnlockRequiresConfiguredVault() = runTest {
        val repo = FakeRepository(listOf(sampleItem(1)))
        val lock = FakeVaultLockStore(configured = true, pin = "1357", hidden = true)
        val vm = newViewModel(repo, vaultLock = lock)
        assertTrue(vm.state.value.vaultHiddenEntry)
        vm.setVaultHiddenEntry(false)
        assertEquals(false, lock.hiddenSaved)
        assertFalse(vm.state.value.vaultHiddenEntry)
        vm.setVaultHiddenEntry(true)
        assertTrue(vm.state.value.vaultHiddenEntry)
        assertTrue(lock.hidden)

        val unconfiguredLock = FakeVaultLockStore()
        val vm2 = newViewModel(repo, vaultLock = unconfiguredLock)
        vm2.unlockVaultWithBiometric()
        assertFalse(vm2.state.value.vaultConfigured)
    }

    @Test
    fun cleanupLoadsFingerprintsByContentAndPrunesDeletedIds() = runTest {
        val a1 = sampleItem(1, sizeBytes = 5000L, width = 300, height = 200, dateAddedSec = 10L)
        val a2 = sampleItem(2, sizeBytes = 5000L, width = 300, height = 200, dateAddedSec = 20L)
        val similarKeep = sampleItem(3, sizeBytes = 7000L, width = 4000, height = 3000, dateAddedSec = 30L)
        val similarDrop = sampleItem(4, sizeBytes = 8000L, width = 2000, height = 1500, dateAddedSec = 40L)
        val hidden = sampleItem(5, sizeBytes = 9000L, width = 100, height = 100, dateAddedSec = 50L)
        val repo = FakeRepository(listOf(a1, a2, similarKeep, similarDrop, hidden))
        val vault = FakePrivateVault().apply {
            entries += PrivateEntry(
                id = "p-5",
                sourceId = 5L,
                displayName = hidden.displayName,
                mimeType = hidden.mimeType,
                isVideo = false,
                width = hidden.width,
                height = hidden.height,
                durationMs = 0L,
                sizeBytes = hidden.sizeBytes,
                addedAtSec = 100L,
            )
        }
        val provider = FakeFingerprintProvider(
            mapOf(
                1L to MediaFingerprint(sha256 = "same", perceptualHash = 0L),
                2L to MediaFingerprint(sha256 = "same", perceptualHash = 0L),
                3L to MediaFingerprint(sha256 = "photo-3", perceptualHash = 0b01L),
                4L to MediaFingerprint(sha256 = "photo-4", perceptualHash = 0b11L),
                5L to MediaFingerprint(sha256 = "hidden", perceptualHash = 0L),
            ),
        )
        val vm = newViewModel(repo, vault = vault, fingerprints = provider)
        assertEquals(0, provider.calls)
        vm.openExtra(ExtraScreen.CLEANUP)
        assertEquals(1, provider.calls)
        assertTrue(provider.lastItems.none { it.id == 5L }, "私密图集媒体不参与清理分析")
        val cleanup = vm.state.value.cleanup
        assertEquals(1, cleanup.duplicateGroups.size)
        assertEquals(listOf(1L), cleanup.duplicateRemovable.map { it.id })
        assertEquals(1, cleanup.similarGroups.size)
        assertEquals(listOf(3L, 4L), cleanup.similarGroups.first().items.map { it.id })
        assertEquals(listOf(4L), cleanup.similarRemovable.map { it.id })

        vm.onDeleteConfirmed(setOf(4L))
        assertTrue(vm.state.value.cleanup.similarGroups.isEmpty())
        assertEquals(1, vm.state.value.cleanup.duplicateGroups.size)
    }

    @Test
    fun cleanupFingerprintFailureFallsBackToLegacyGrouping() = runTest {
        val a1 = sampleItem(1, sizeBytes = 5000L, dateAddedSec = 10L)
        val a2 = sampleItem(2, sizeBytes = 5000L, dateAddedSec = 20L)
        val repo = FakeRepository(listOf(a1, a2))
        val provider = FakeFingerprintProvider(
            mapOf(1L to MediaFingerprint(sha256 = "same"), 2L to MediaFingerprint(sha256 = "same")),
            fail = true,
        )
        val vm = newViewModel(repo, fingerprints = provider)
        vm.loadCleanup()
        val state = vm.state.value
        assertTrue(state.cleanupLoaded)
        assertFalse(state.cleanupLoading)
        assertEquals(listOf(1L), state.cleanup.duplicateRemovable.map { it.id })
        assertTrue(state.cleanup.similarGroups.isEmpty())
    }
}
