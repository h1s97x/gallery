package com.zenkit.gallery.domain

import com.zenkit.gallery.sampleItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AlbumGrouperTest {

    @Test
    fun groupsByBucketAndPicksLatestAsCover() {
        val a1 = sampleItem(1, dateAddedSec = 100, bucketId = 1, bucketName = "Camera")
        val a2 = sampleItem(2, dateAddedSec = 300, bucketId = 1, bucketName = "Camera", isVideo = true)
        val a3 = sampleItem(3, dateAddedSec = 200, bucketId = 1, bucketName = "Camera")
        val b1 = sampleItem(4, dateAddedSec = 400, bucketId = 2, bucketName = "Screenshots")

        val albums = AlbumGrouper.group(listOf(a1, a2, a3, b1))

        assertEquals(2, albums.size)
        val screenshots = albums[0]
        assertEquals("截图", screenshots.name)
        assertEquals(2L, screenshots.bucketId)
        assertEquals(1, screenshots.itemCount)
        assertEquals(4L, screenshots.coverId)
        assertFalse(screenshots.coverIsVideo)

        val camera = albums[1]
        assertEquals("相机", camera.name)
        assertEquals("Camera", camera.rawName)
        assertEquals(3, camera.itemCount)
        assertEquals(2L, camera.coverId)
        assertTrue(camera.coverIsVideo)
        assertEquals(300L, camera.latestDateSec)
    }

    @Test
    fun ordersByLatestDateThenCountThenBucketId() {
        val olderButMany = (1..3).map { sampleItem(it.toLong(), dateAddedSec = 10, bucketId = 5, bucketName = "A") }
        val newerFew = listOf(sampleItem(10, dateAddedSec = 50, bucketId = 6, bucketName = "B"))
        val sameDateSmall = listOf(sampleItem(20, dateAddedSec = 10, bucketId = 3, bucketName = "C"))
        val sameDateBig = listOf(
            sampleItem(30, dateAddedSec = 10, bucketId = 4, bucketName = "D"),
            sampleItem(31, dateAddedSec = 10, bucketId = 4, bucketName = "D"),
        )

        val albums = AlbumGrouper.group(olderButMany + newerFew + sameDateSmall + sameDateBig)

        assertEquals(listOf(6L, 5L, 4L, 3L), albums.map { it.bucketId })
    }

    @Test
    fun blankBucketNameFallsBackToOther() {
        val item = sampleItem(1, bucketId = 9, bucketName = "   ")
        val album = AlbumGrouper.group(listOf(item)).single()
        assertEquals(BucketLabels.FALLBACK, album.name)
    }

    @Test
    fun emptyInputReturnsEmpty() {
        assertTrue(AlbumGrouper.group(emptyList()).isEmpty())
    }
}
