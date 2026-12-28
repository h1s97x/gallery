package com.zenkit.gallery.domain

import com.zenkit.gallery.sampleItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MediaFilterTest {

    private val image = sampleItem(1)
    private val video = sampleItem(2, isVideo = true)
    private val favorites = setOf(1L)

    @Test
    fun matchesRules() {
        assertTrue(MediaFilter.ALL.matches(image, emptySet()))
        assertTrue(MediaFilter.ALL.matches(video, emptySet()))

        assertTrue(MediaFilter.IMAGES.matches(image, emptySet()))
        assertFalse(MediaFilter.IMAGES.matches(video, emptySet()))

        assertTrue(MediaFilter.VIDEOS.matches(video, emptySet()))
        assertFalse(MediaFilter.VIDEOS.matches(image, emptySet()))

        assertTrue(MediaFilter.FAVORITES.matches(image, favorites))
        assertFalse(MediaFilter.FAVORITES.matches(video, favorites))
    }

    @Test
    fun itemDerivedFields() {
        assertEquals("content://media/external/images/media/1", image.contentUri)
        assertEquals("content://media/external/video/media/2", video.contentUri)
        assertEquals("相机", image.albumLabel)
        assertEquals(12_000_000L, image.pixelCount)
        assertEquals(0L, sampleItem(3, isVideo = true).copy(width = 0, height = 0).pixelCount)
    }
}
