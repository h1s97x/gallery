package com.zenkit.gallery.domain

import com.zenkit.gallery.sampleItem
import kotlin.test.Test
import kotlin.test.assertEquals

class PinnedAlbumTest {

    @Test
    fun fromOrderKeepsKnownOrderAndAppendsMissing() {
        val parsed = PinnedAlbum.fromOrder(listOf("favorites", "unknown", "recent", "favorites"))
        assertEquals(
            listOf(PinnedAlbum.FAVORITES, PinnedAlbum.RECENT, PinnedAlbum.CAMERA, PinnedAlbum.VIDEOS, PinnedAlbum.SCREENSHOTS, PinnedAlbum.LIVE),
            parsed,
        )
        assertEquals(PinnedAlbum.DEFAULT_ORDER, PinnedAlbum.fromOrder(emptyList()))
        assertEquals(PinnedAlbum.DEFAULT_ORDER, PinnedAlbum.fromOrder(null))
    }

    @Test
    fun keysRoundTripAndMove() {
        val order = PinnedAlbum.DEFAULT_ORDER
        assertEquals(order, PinnedAlbum.fromOrder(PinnedAlbum.parseKeys(PinnedAlbum.toKeys(order))))
        assertEquals(emptyList(), PinnedAlbum.parseKeys(null))
        assertEquals(emptyList(), PinnedAlbum.parseKeys(" , "))
        val moved = PinnedAlbum.move(order, 0, 1)
        assertEquals(listOf(PinnedAlbum.CAMERA, PinnedAlbum.RECENT), moved.take(2))
        assertEquals(order, PinnedAlbum.move(order, 0, -1))
        assertEquals(order, PinnedAlbum.move(order, order.lastIndex, 1))
        assertEquals(order, PinnedAlbum.move(order, 9, 1))
    }

    @Test
    fun pinnedItemsFilterCorrectly() {
        val items = listOf(
            sampleItem(1, bucketName = "Camera", dateAddedSec = 100L),
            sampleItem(2, isVideo = true, bucketName = "Camera", dateAddedSec = 200L),
            sampleItem(3, bucketName = "Screenshots", dateAddedSec = 300L),
            sampleItem(4, isMotionPhoto = true, dateAddedSec = 400L),
            sampleItem(5, bucketName = "WeiXin", dateAddedSec = 500L),
        )
        assertEquals(listOf(5L, 4L, 3L, 2L, 1L), PinnedAlbum.RECENT.items(items, emptySet()).map { it.id })
        assertEquals(listOf(4L, 2L, 1L), PinnedAlbum.CAMERA.items(items, emptySet()).map { it.id })
        assertEquals(listOf(2L), PinnedAlbum.VIDEOS.items(items, emptySet()).map { it.id })
        assertEquals(listOf(3L), PinnedAlbum.SCREENSHOTS.items(items, emptySet()).map { it.id })
        assertEquals(listOf(5L, 1L), PinnedAlbum.FAVORITES.items(items, setOf(1L, 5L)).map { it.id })
        assertEquals(listOf(4L), PinnedAlbum.LIVE.items(items, emptySet()).map { it.id })
    }
}
