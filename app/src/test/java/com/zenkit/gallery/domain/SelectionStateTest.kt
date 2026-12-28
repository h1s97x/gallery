package com.zenkit.gallery.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SelectionStateTest {

    @Test
    fun startSelectsSingleItem() {
        val state = SelectionState.start(7L)
        assertTrue(state.active)
        assertEquals(1, state.count)
        assertTrue(state.isSelected(7L))
    }

    @Test
    fun toggleAddsAndRemoves() {
        var state = SelectionState.start(1L)
        state = state.toggle(2L)
        assertEquals(setOf(1L, 2L), state.selected)
        state = state.toggle(1L)
        assertEquals(setOf(2L), state.selected)
        assertEquals(1, state.count)
    }

    @Test
    fun deselectingLastItemExitsSelectionMode() {
        val state = SelectionState.start(5L).toggle(5L)
        assertFalse(state.active)
        assertTrue(state.isEmpty)
        assertEquals(0, state.count)
    }

    @Test
    fun selectAllAndClear() {
        val state = SelectionState().selectAll(listOf(1L, 2L, 3L))
        assertTrue(state.active)
        assertEquals(setOf(1L, 2L, 3L), state.selected)
        assertEquals(0, SelectionState().selectAll(emptyList()).count)
        assertEquals(0, state.clear().count)
        assertFalse(state.clear().active)
    }

    @Test
    fun removeDropsIdsAndExitsWhenEmpty() {
        val state = SelectionState.start(1L).toggle(2L)
        val partial = state.remove(setOf(1L))
        assertEquals(setOf(2L), partial.selected)
        assertTrue(partial.active)
        val emptied = partial.remove(setOf(2L))
        assertFalse(emptied.active)
        assertTrue(emptied.isEmpty)
        // 移除不存在的 id 不改变状态
        assertEquals(state, state.remove(setOf(99L)))
    }
}
