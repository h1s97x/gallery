package com.zenkit.gallery.ui

import com.zenkit.gallery.sampleItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchViewModelTest {

    private fun newViewModel(repo: FakeRepository): GalleryViewModel = GalleryViewModel(
        repository = repo,
        preferences = FakePreferences(),
        sdkInt = 36,
        scope = CoroutineScope(Dispatchers.Unconfined),
    )

    @Test
    fun setSearchQueryUpdatesStateAndClearsSelection() {
        val vm = newViewModel(FakeRepository(listOf(sampleItem(1L), sampleItem(2L))))
        vm.refresh()
        vm.selectIds(listOf(1L))
        assertTrue(vm.state.value.selection.active)

        vm.setSearchQuery("视频")
        val state = vm.state.value
        assertEquals("视频", state.searchQuery)
        assertFalse(state.selection.active)

        vm.setSearchQuery("视频")
        assertEquals("视频", vm.state.value.searchQuery)
    }

    @Test
    fun clearSearchResetsQuery() {
        val vm = newViewModel(FakeRepository(listOf(sampleItem(1L))))
        vm.refresh()
        vm.setSearchQuery("2026")
        vm.clearSearch()
        assertEquals("", vm.state.value.searchQuery)
    }

    @Test
    fun changingFilterKeepsSearchQueryAndClearsSelection() {
        val vm = newViewModel(
            FakeRepository(
                listOf(
                    sampleItem(1L, bucketId = 100L, bucketName = "Camera"),
                    sampleItem(2L, isVideo = true, bucketId = 100L, bucketName = "Camera"),
                ),
            ),
        )
        vm.refresh()
        vm.setSearchQuery("相机")
        vm.selectIds(listOf(1L))
        vm.selectFilter(com.zenkit.gallery.domain.MediaFilter.VIDEOS)
        assertEquals("相机", vm.state.value.searchQuery)
        assertFalse(vm.state.value.selection.active)
    }
}
