package com.zenkit.gallery.domain

import com.zenkit.gallery.sampleItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocationGrouperTest {

    @Test
    fun coordinateFormatting() {
        assertEquals("31.23°N, 121.47°E", LocationGrouper.formatCoordinates(31.23, 121.47))
        assertEquals("33.87°S, 151.21°W", LocationGrouper.formatCoordinates(-33.87, -151.21))
        assertTrue(GeoPoint(31.23, 121.47).isValid)
        assertFalse(GeoPoint(0.0, 0.0).isValid)
        assertFalse(GeoPoint(91.0, 10.0).isValid)
        assertFalse(GeoPoint(10.0, 181.0).isValid)
    }

    @Test
    fun groupsNearbyPointsAndIgnoresInvalid() {
        val items = listOf(
            sampleItem(1, dateAddedSec = 100L),
            sampleItem(2, dateAddedSec = 200L),
            sampleItem(3, dateAddedSec = 300L),
            sampleItem(4, dateAddedSec = 400L),
            sampleItem(5, dateAddedSec = 500L),
        )
        val locations = mapOf(
            1L to GeoPoint(31.234, 121.471),
            2L to GeoPoint(31.236, 121.474), // 同一网格 31.23/121.47（四舍五入后 31.24？见下）
            3L to GeoPoint(39.904, 116.407),
            4L to GeoPoint(0.0, 0.0), // 无效
            5L to GeoPoint(31.232, 121.473),
        )
        val albums = LocationGrouper.group(items, locations)
        // 四舍五入到两位小数：1 与 5 落在 31.23/121.47；2 单独成组 31.24/121.47；3 为 39.90/116.41；4 无效被忽略
        assertEquals(3, albums.size)
        assertEquals(listOf(31.23, 39.9, 31.24), albums.map { it.latitude })
        val shanghai = albums.first { it.latitude == 31.23 }
        assertEquals(listOf(5L, 1L), shanghai.items.map { it.id })
        assertEquals(2, shanghai.itemCount)
        assertEquals(5L, shanghai.coverId)
        assertEquals(500L, shanghai.latestSec)
        assertEquals("31.23°N, 121.47°E", shanghai.name)
        val beijing = albums.first { it.latitude == 39.9 }
        assertEquals(1, beijing.itemCount)
        assertEquals("39.90°N, 116.41°E", beijing.name)
        assertTrue(albums.none { album -> album.items.any { it.id == 4L } })
    }

    @Test
    fun emptyInputsReturnEmpty() {
        assertTrue(LocationGrouper.group(emptyList(), mapOf(1L to GeoPoint(1.0, 2.0))).isEmpty())
        assertTrue(LocationGrouper.group(listOf(sampleItem(1)), emptyMap()).isEmpty())
    }
}
