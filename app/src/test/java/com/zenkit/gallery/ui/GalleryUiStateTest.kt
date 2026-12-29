package com.zenkit.gallery.ui

import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.sampleItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GalleryUiStateTest {

    private val items: List<MediaItem> = (1L..5L).map { sampleItem(it) }

    @Test
    fun visibleListsFilterHiddenPrivateSources() {
        val state = GalleryUiState(
            allItems = items,
            photos = com.zenkit.gallery.domain.PagedItems(items = items, nextOffset = 5, hasMore = false, loaded = true),
            albumItems = com.zenkit.gallery.domain.PagedItems(items = items.reversed(), nextOffset = 5, hasMore = false, loaded = true),
            privateSourceIds = setOf(2L, 4L),
        )
        assertEquals(listOf(1L, 3L, 5L), state.visibleAllItems.map { it.id })
        assertEquals(listOf(1L, 3L, 5L), state.visiblePhotos.map { it.id })
        assertEquals(listOf(5L, 3L, 1L), state.visibleAlbumItems.map { it.id })
    }

    @Test
    fun selectableItemsPreferOpenAlbumAndIgnorePrivateSources() {
        val noPrivate = GalleryUiState(
            allItems = items,
            photos = com.zenkit.gallery.domain.PagedItems(items = items, nextOffset = 5, hasMore = false, loaded = true),
        )
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), noPrivate.selectableItems.map { it.id })

        val withAlbum = noPrivate.copy(
            albumOpen = AlbumRoute(1L, "相机"),
            albumItems = com.zenkit.gallery.domain.PagedItems(
                items = listOf(sampleItem(3), sampleItem(5)),
                nextOffset = 2,
                hasMore = false,
                loaded = true,
            ),
            privateSourceIds = setOf(5L),
        )
        assertEquals(listOf(3L), withAlbum.selectableItems.map { it.id })
    }

    @Test
    fun viewerItemsChooseOriginListWithPrivateFilter() {
        val state = GalleryUiState(
            allItems = items,
            photos = com.zenkit.gallery.domain.PagedItems(items = listOf(sampleItem(1), sampleItem(2)), nextOffset = 2, hasMore = false, loaded = true),
            albumItems = com.zenkit.gallery.domain.PagedItems(items = listOf(sampleItem(3), sampleItem(2)), nextOffset = 2, hasMore = false, loaded = true),
            privateSourceIds = setOf(2L),
        )
        assertEquals(listOf(1L), state.viewerItems(ViewerOrigin.PHOTOS).map { it.id })
        assertEquals(listOf(3L), state.viewerItems(ViewerOrigin.ALBUM).map { it.id })
    }

    @Test
    fun emptyPrivateSourceSetSkipsFiltering() {
        val state = GalleryUiState(
            allItems = items,
            photos = com.zenkit.gallery.domain.PagedItems(items = items, nextOffset = 5, hasMore = false, loaded = true),
        )
        assertTrue(state.privateSourceIds.isEmpty())
        assertEquals(state.allItems, state.visibleAllItems)
        assertEquals(state.photos.items, state.visiblePhotos)
        assertFalse(state.visiblePhotos.isEmpty())
    }
}
