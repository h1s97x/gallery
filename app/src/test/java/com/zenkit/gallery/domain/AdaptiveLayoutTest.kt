package com.zenkit.gallery.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class AdaptiveLayoutTest {

    @Test
    fun phoneKeepsPreferredPhotoColumns() {
        assertEquals(3, AdaptiveLayout.photoColumns(360, 3))
        assertEquals(4, AdaptiveLayout.photoColumns(411, 4))
        assertEquals(5, AdaptiveLayout.photoColumns(599, 5))
    }

    @Test
    fun mediumWidthUsesAtLeastFourPhotoColumns() {
        assertEquals(4, AdaptiveLayout.photoColumns(600, 3))
        assertEquals(4, AdaptiveLayout.photoColumns(673, 3))
        assertEquals(4, AdaptiveLayout.photoColumns(700, 4))
        assertEquals(5, AdaptiveLayout.photoColumns(700, 5))
    }

    @Test
    fun expandedWidthUsesAtLeastFivePhotoColumns() {
        assertEquals(5, AdaptiveLayout.photoColumns(840, 3))
        assertEquals(5, AdaptiveLayout.photoColumns(950, 4))
        assertEquals(5, AdaptiveLayout.photoColumns(1280, 5))
    }

    @Test
    fun albumColumnsFollowWidthTiers() {
        assertEquals(2, AdaptiveLayout.albumColumns(0))
        assertEquals(2, AdaptiveLayout.albumColumns(411))
        assertEquals(2, AdaptiveLayout.albumColumns(599))
        assertEquals(3, AdaptiveLayout.albumColumns(600))
        assertEquals(3, AdaptiveLayout.albumColumns(839))
        assertEquals(4, AdaptiveLayout.albumColumns(840))
        assertEquals(4, AdaptiveLayout.albumColumns(1280))
    }
}
