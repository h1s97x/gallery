package com.zenkit.gallery.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FavoritesCodecTest {

    @Test
    fun encodeSortsAndDropsInvalidIds() {
        assertEquals("1,2,30", FavoritesCodec.encode(setOf(30L, 2L, 1L)))
        assertEquals("5", FavoritesCodec.encode(setOf(5L, 0L, -3L)))
        assertEquals("", FavoritesCodec.encode(emptySet()))
    }

    @Test
    fun decodeHandlesNullBlankAndGarbage() {
        assertTrue(FavoritesCodec.decode(null).isEmpty())
        assertTrue(FavoritesCodec.decode("").isEmpty())
        assertTrue(FavoritesCodec.decode("   ").isEmpty())
        assertEquals(setOf(1L, 2L, 30L), FavoritesCodec.decode("1,2,30"))
        assertEquals(setOf(7L, 8L), FavoritesCodec.decode(" 7 , bad , -1 , 0 , 8 , 7 "))
    }

    @Test
    fun roundTripIsStable() {
        val ids = setOf(42L, 7L, 1000L)
        assertEquals(ids, FavoritesCodec.decode(FavoritesCodec.encode(ids)))
    }

    @Test
    fun toggleAddsAndRemoves() {
        assertEquals(setOf(1L), FavoritesCodec.toggle(emptySet(), 1L))
        assertEquals(setOf(2L), FavoritesCodec.toggle(setOf(1L, 2L), 1L))
        assertTrue(FavoritesCodec.toggle(setOf(1L), 1L).isEmpty())
    }
}
