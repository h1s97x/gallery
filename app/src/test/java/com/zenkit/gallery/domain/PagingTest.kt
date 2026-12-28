package com.zenkit.gallery.domain

import com.zenkit.gallery.sampleItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PagingTest {

    @Test
    fun defaultStateIsNotLoadedAndAllowsLoading() {
        val state = PagedItems()
        assertTrue(state.isEmpty)
        assertTrue(state.canLoadMore)
        assertFalse(state.loaded)
    }

    @Test
    fun appendKeepsOrderAndDeduplicatesById() {
        val first = PagedItems().append(MediaPage(listOf(sampleItem(3), sampleItem(2)), nextOffset = 2, hasMore = true))
        assertTrue(first.loaded)
        assertEquals(listOf(3L, 2L), first.items.map { it.id })

        // 第二页出现与第一页重复的 id（并发删除导致 offset 偏移时可能发生）
        val second = first.append(MediaPage(listOf(sampleItem(2), sampleItem(1)), nextOffset = 3, hasMore = true))
        assertEquals(listOf(3L, 2L, 1L), second.items.map { it.id })
        assertEquals(3, second.nextOffset)
        assertTrue(second.hasMore)
    }

    @Test
    fun emptyPageStopsPagingEvenIfHasMoreClaimed() {
        val state = PagedItems().append(MediaPage(emptyList(), nextOffset = 0, hasMore = true))
        assertFalse(state.hasMore)
        assertTrue(state.loaded)
        assertTrue(state.isEmpty)
    }

    @Test
    fun lastPageMarksHasMoreFalse() {
        val state = PagedItems().append(MediaPage(listOf(sampleItem(1)), nextOffset = 1, hasMore = false))
        assertFalse(state.hasMore)
        assertEquals(1, state.nextOffset)
    }

    @Test
    fun removeIdsRewindsNextOffset() {
        val state = PagedItems().append(MediaPage(listOf(sampleItem(1), sampleItem(2), sampleItem(3)), nextOffset = 3, hasMore = true))
        val after = state.removeIds(setOf(2L))
        assertEquals(listOf(1L, 3L), after.items.map { it.id })
        assertEquals(2, after.nextOffset)
    }

    @Test
    fun removeIdsIgnoresUnknownAndEmpty() {
        val state = PagedItems().append(MediaPage(listOf(sampleItem(1)), nextOffset = 1, hasMore = false))
        assertEquals(state, state.removeIds(emptySet()))
        assertEquals(state, state.removeIds(setOf(99L)))
        assertEquals(0, state.removeIds(setOf(1L)).nextOffset)
        assertTrue(state.removeIds(setOf(1L)).isEmpty)
    }

    @Test
    fun removeIdsNeverProducesNegativeOffset() {
        val state = PagedItems(items = listOf(sampleItem(1)), nextOffset = 0, hasMore = true, loaded = true)
        assertEquals(0, state.removeIds(setOf(1L)).nextOffset)
    }
}
