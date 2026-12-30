package com.zenkit.gallery.ui

import com.zenkit.gallery.domain.AlbumEditPolicy
import com.zenkit.gallery.domain.AlbumWriteResult
import com.zenkit.gallery.sampleItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AlbumEditViewModelTest {

    private fun newViewModel(
        repo: FakeRepository,
        prefs: FakePreferences = FakePreferences(),
    ): GalleryViewModel = GalleryViewModel(
        repository = repo,
        preferences = prefs,
        sdkInt = 36,
        scope = CoroutineScope(Dispatchers.Unconfined),
    )

    @Test
    fun createAlbumPersistsPlaceholderAndRejectsDuplicate() {
        val repo = FakeRepository(listOf(sampleItem(1L, bucketId = 100L, bucketName = "Camera")))
        val prefs = FakePreferences()
        val vm = newViewModel(repo, prefs)
        vm.refresh()

        vm.createAlbum("旅行")
        assertEquals(listOf("旅行"), prefs.customAlbums)
        val placeholder = vm.state.value.albums.firstOrNull { it.name == "旅行" }
        assertNotNull(placeholder)
        assertEquals(0, placeholder.itemCount)
        assertTrue(placeholder.bucketId < 0L)
        assertEquals("已新建相册「旅行」，多选照片后点移动即可加入", vm.state.value.message)

        vm.consumeMessage()
        vm.createAlbum("旅行")
        assertEquals("已存在同名相册「旅行」", vm.state.value.error)
        assertEquals(listOf("旅行"), prefs.customAlbums)

        vm.consumeError()
        vm.createAlbum("Camera")
        assertEquals("已存在同名相册「Camera」", vm.state.value.error)
    }

    @Test
    fun renamePlaceholderUpdatesLocalAlbum() {
        val repo = FakeRepository(emptyList())
        val prefs = FakePreferences(initialCustomAlbums = listOf("旅行"))
        val vm = newViewModel(repo, prefs)
        val placeholder = AlbumEditPolicy.placeholderBucketId("旅行")

        vm.renameAlbum(placeholder, "假期")

        assertEquals(listOf("假期"), prefs.customAlbums)
        assertEquals(listOf("假期"), vm.state.value.albums.map { it.name })
        assertTrue(repo.renameCalls.isEmpty())
        assertEquals("已重命名为「假期」", vm.state.value.message)
    }

    @Test
    fun renameRealAlbumRequestsConsentThenAppliesAfterGrant() {
        val repo = FakeRepository(
            listOf(
                sampleItem(1L, bucketId = 100L, bucketName = "Camera"),
                sampleItem(2L, bucketId = 100L, bucketName = "Camera"),
                sampleItem(3L, bucketId = 200L, bucketName = "Screenshots"),
            ),
        )
        val vm = newViewModel(repo)
        vm.refresh()
        val album = vm.state.value.albums.first { it.bucketId == 100L }
        vm.openAlbum(album)

        vm.renameAlbum(100L, "旅行")
        val firstCall = repo.renameCalls.single()
        assertEquals("旅行", firstCall.second)
        assertFalse(firstCall.third)
        assertEquals(2, firstCall.first.size)
        assertTrue(repo.renameCalls.single().first.all { it.bucketId == 100L })
        val consent = vm.state.value.pendingWriteConsent
        assertNotNull(consent)
        assertEquals(2, consent.uris.size)
        assertTrue(consent.title.contains("旅行"))

        vm.clearWriteConsent()
        assertNull(vm.state.value.pendingWriteConsent)
        vm.onWriteConsentResult(granted = false)
        assertEquals("已取消修改", vm.state.value.message)
        assertEquals(1, repo.renameCalls.size)

        vm.consumeMessage()
        vm.renameAlbum(100L, "旅行")
        vm.clearWriteConsent()
        vm.onWriteConsentResult(granted = true)
        assertEquals(3, repo.renameCalls.size)
        assertTrue(repo.renameCalls.last().third)
        assertEquals("已重命名为「旅行」", vm.state.value.message)
        assertEquals("旅行", vm.state.value.albumOpen?.name)
        assertTrue(vm.state.value.albums.any { it.bucketId == 100L && it.name == "旅行" })
    }

    @Test
    fun moveSelectedToAlbumClearsSelectionAfterConsent() {
        val repo = FakeRepository(
            listOf(
                sampleItem(1L, bucketId = 100L, bucketName = "Camera"),
                sampleItem(2L, bucketId = 100L, bucketName = "Camera"),
                sampleItem(3L, bucketId = 100L, bucketName = "Camera"),
            ),
        )
        val vm = newViewModel(repo)
        vm.refresh()
        vm.selectIds(listOf(1L, 3L))

        vm.moveSelectedToAlbum("旅行")
        assertEquals(2, repo.moveCalls.single().first.size)
        assertEquals("旅行", repo.moveCalls.single().second)
        assertNotNull(vm.state.value.pendingWriteConsent)
        assertTrue(vm.state.value.selection.selected.containsAll(setOf(1L, 3L)))

        vm.clearWriteConsent()
        vm.onWriteConsentResult(granted = true)
        assertTrue(repo.moveCalls.last().third)
        assertEquals("已移动 2 项到「旅行」", vm.state.value.message)
        assertFalse(vm.state.value.selection.active)
        assertNull(vm.state.value.pendingWriteConsent)
    }

    @Test
    fun moveRejectsEmptySelectionAndInvalidName() {
        val repo = FakeRepository(listOf(sampleItem(1L)))
        val vm = newViewModel(repo)
        vm.refresh()

        vm.moveSelectedToAlbum("旅行")
        assertEquals("请先选择要移动的项目", vm.state.value.error)

        vm.consumeError()
        vm.selectIds(listOf(1L))
        vm.moveSelectedToAlbum("a/b")
        assertNotNull(vm.state.value.error)
        assertTrue(repo.moveCalls.isEmpty())
    }

    @Test
    fun unsupportedWriteSurfacesMessageAndClearsConsent() {
        val repo = FakeRepository(listOf(sampleItem(1L, bucketId = 100L, bucketName = "Camera")))
        repo.renameResult = { _, _, consent ->
            if (!consent) {
                AlbumWriteResult.RequiresConsent(listOf("content://media/external/images/media/1"))
            } else {
                AlbumWriteResult.Unsupported("当前系统版本不支持应用内修改相册，请前往系统相册或文件管理操作")
            }
        }
        val vm = newViewModel(repo)
        vm.refresh()

        vm.renameAlbum(100L, "旅行")
        vm.clearWriteConsent()
        vm.onWriteConsentResult(granted = true)

        assertEquals("当前系统版本不支持应用内修改相册，请前往系统相册或文件管理操作", vm.state.value.error)
        assertNull(vm.state.value.pendingWriteConsent)
        assertEquals("相机", vm.state.value.albums.first { it.bucketId == 100L }.name)
    }
}
