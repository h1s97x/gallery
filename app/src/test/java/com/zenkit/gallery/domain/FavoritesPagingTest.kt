package com.zenkit.gallery.domain

import com.zenkit.gallery.sampleItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FavoritesPagingTest {

    @Test
    fun pagesThroughMoreThanEightHundredFavorites() {
        // 1200 条媒体，其中 1000 条是收藏：此前 SQL IN 上限 800 会丢掉 200 条
        val items = (1L..1200L).map { sampleItem(it) }
        val favorites = (1L..1000L).toSet()
        val collected = ArrayList<Long>()
        var offset = 0
        var pages = 0
        while (true) {
            val page = FavoritesPaging.page(items, favorites, offset, 60)
            collected += page.items.map { it.id }
            offset = page.nextOffset
            pages++
            if (!page.hasMore) break
        }
        assertEquals(1000, collected.size)
        assertEquals((1L..1000L).toList(), collected, "按候选列表顺序返回全部收藏")
        assertEquals(17, pages)
    }

    @Test
    fun filtersNonFavoritesAndKeepsOrder() {
        val items = listOf(sampleItem(5), sampleItem(3), sampleItem(9), sampleItem(1))
        val page = FavoritesPaging.page(items, setOf(1L, 5L, 9L, 404L), offset = 0, limit = 2)
        assertEquals(listOf(5L, 9L), page.items.map { it.id })
        assertEquals(2, page.nextOffset)
        assertTrue(page.hasMore)

        val next = FavoritesPaging.page(items, setOf(1L, 5L, 9L, 404L), offset = 2, limit = 2)
        assertEquals(listOf(1L), next.items.map { it.id })
        assertEquals(3, next.nextOffset)
        assertFalse(next.hasMore)
    }

    @Test
    fun emptyFavoritesOrEmptyItemsReturnsNoMore() {
        val items = (1L..5L).map { sampleItem(it) }
        val none = FavoritesPaging.page(items, emptySet(), 0, 60)
        assertTrue(none.items.isEmpty())
        assertFalse(none.hasMore)

        val empty = FavoritesPaging.page(emptyList(), setOf(1L), 10, 60)
        assertTrue(empty.items.isEmpty())
        assertEquals(10, empty.nextOffset)
        assertFalse(empty.hasMore)
    }

    @Test
    fun offsetBeyondSizeAndLimitCoercion() {
        val items = (1L..3L).map { sampleItem(it) }
        val beyond = FavoritesPaging.page(items, setOf(1L, 2L), offset = 5, limit = 60)
        assertTrue(beyond.items.isEmpty())
        assertEquals(5, beyond.nextOffset)
        assertFalse(beyond.hasMore)

        val coerced = FavoritesPaging.page(items, setOf(1L, 2L), offset = 0, limit = 0)
        assertEquals(listOf(1L), coerced.items.map { it.id })
        assertEquals(1, coerced.nextOffset)
        assertTrue(coerced.hasMore)
    }
}
