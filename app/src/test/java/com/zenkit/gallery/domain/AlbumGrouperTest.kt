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
    fun sortsByCountThenRecentThenBucketId() {
        val a = sampleItem(1, dateAddedSec = 50, bucketId = 1, bucketName = "Alpha")
        val b = (1L..3L).map { sampleItem(10 + it, dateAddedSec = 10, bucketId = 2, bucketName = "Beta") }
        val c = (1L..3L).map { sampleItem(20 + it, dateAddedSec = 10, bucketId = 3, bucketName = "Gamma") }
        val d = listOf(sampleItem(30, dateAddedSec = 99, bucketId = 4, bucketName = "Delta"))

        val all = listOf(a) + b + c + d
        val byCount = AlbumGrouper.group(all, AlbumSort.COUNT)
        assertEquals(listOf(2L, 3L, 4L, 1L), byCount.map { it.bucketId }, "同数量按最近时间倒序，再按 bucketId 升序")
        assertEquals(AlbumGrouper.group(all), AlbumGrouper.group(all, AlbumSort.RECENT))
    }

    @Test
    fun sortsByNameUsingCollatorAndBucketIdTieBreak() {
        val gamma = sampleItem(1, bucketId = 5, bucketName = "Gamma")
        val alphaOld = sampleItem(2, bucketId = 2, bucketName = "Alpha")
        val alphaNew = sampleItem(3, bucketId = 1, bucketName = "Alpha")
        val beta = sampleItem(4, bucketId = 3, bucketName = "Beta")

        val albums = AlbumGrouper.group(listOf(gamma, alphaOld, alphaNew, beta))
        val byName = AlbumGrouper.sort(albums, AlbumSort.NAME)
        assertEquals(listOf("Alpha", "Alpha", "Beta", "Gamma"), byName.map { it.name })
        assertEquals(listOf(1L, 2L, 3L, 5L), byName.map { it.bucketId }, "同名按 bucketId 升序")
    }

    @Test
    fun albumSortFromNameFallsBackToDefault() {
        assertEquals(AlbumSort.RECENT, AlbumSort.fromName(null))
        assertEquals(AlbumSort.RECENT, AlbumSort.fromName("bogus"))
        assertEquals(AlbumSort.COUNT, AlbumSort.fromName("COUNT"))
        assertEquals(AlbumSort.DEFAULT, AlbumSort.RECENT)
    }

    @Test
    fun takenTimeDecidesLatestCoverAndDate() {
        val oldImport = sampleItem(1, dateAddedSec = 500, bucketId = 1, bucketName = "Camera")
        val newShoot = sampleItem(2, dateAddedSec = 100, dateTakenMs = 900_000L, bucketId = 1, bucketName = "Camera")
        val album = AlbumGrouper.group(listOf(oldImport, newShoot)).single()
        assertEquals(2L, album.coverId)
        assertEquals(900L, album.latestDateSec)
    }

    @Test
    fun emptyInputReturnsEmpty() {
        assertTrue(AlbumGrouper.group(emptyList()).isEmpty())
    }
}
