package com.zenkit.gallery.domain

import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MediaSearchTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val takenMs = LocalDateTime.of(2026, 12, 25, 10, 30)
        .atZone(zone).toInstant().toEpochMilli()

    private fun item(
        id: Long,
        name: String,
        bucketName: String = "Camera",
        isVideo: Boolean = false,
        mime: String = "image/jpeg",
        motion: Boolean = false,
        taken: Long = takenMs,
    ) = MediaItem(
        id = id,
        isVideo = isVideo,
        displayName = name,
        mimeType = mime,
        dateAddedSec = taken / 1000L,
        dateModifiedSec = taken / 1000L,
        sizeBytes = 1000L,
        width = 4000,
        height = 3000,
        durationMs = if (isVideo) 5000L else 0L,
        bucketId = 100L,
        bucketName = bucketName,
        relativePath = "DCIM/$bucketName/",
        dateTakenMs = taken,
        isMotionPhoto = motion,
    )

    @Test
    fun blankQueryReturnsAllItems() {
        val items = listOf(item(1L, "a.jpg"), item(2L, "b.jpg"))
        assertEquals(items, MediaSearch.filter(items, "   ", zone))
    }

    @Test
    fun matchesFileNameAlbumAndPathCaseInsensitively() {
        val items = listOf(
            item(1L, "IMG_20261225.jpg", bucketName = "Camera"),
            item(2L, "holiday.png", bucketName = "Screenshots"),
        )
        assertEquals(listOf(2L), MediaSearch.filter(items, "HOLIDAY", zone).map { it.id })
        assertEquals(listOf(1L), MediaSearch.filter(items, "img_2026", zone).map { it.id })
        assertEquals(listOf(2L), MediaSearch.filter(items, "截图", zone).map { it.id })
        assertEquals(listOf(2L), MediaSearch.filter(items, "screenshots", zone).map { it.id })
    }

    @Test
    fun multipleTokensRequireAllMatches() {
        val items = listOf(
            item(1L, "beach.jpg", bucketName = "Camera"),
            item(2L, "beach.mp4", bucketName = "Camera", isVideo = true, mime = "video/mp4"),
        )
        assertEquals(listOf(2L), MediaSearch.filter(items, "beach 视频", zone).map { it.id })
        assertTrue(MediaSearch.filter(items, "beach 相机 图片", zone).map { it.id } == listOf(1L))
    }

    @Test
    fun matchesDatesInSeveralFormats() {
        val items = listOf(item(1L, "a.jpg"))
        val queries = listOf("2026", "2026年12月25日", "2026-12-25", "2026/12/25", "12月25日")
        for (query in queries) {
            assertEquals(listOf(1L), MediaSearch.filter(items, query, zone).map { it.id }, query)
        }
        assertTrue(MediaSearch.filter(items, "2026-12-24", zone).isEmpty())
    }

    @Test
    fun matchesTypeKeywordsForVideoGifLiveAndPanorama() {
        val video = item(1L, "clip.mp4", isVideo = true, mime = "video/mp4")
        val gif = item(2L, "cat.gif", mime = "image/gif")
        val live = item(3L, "live.jpg", motion = true)
        val normal = item(4L, "plain.jpg")

        assertTrue(MediaSearch.matches(video, "视频", zone))
        assertTrue(MediaSearch.matches(gif, "gif", zone))
        assertTrue(MediaSearch.matches(gif, "动图", zone))
        assertTrue(MediaSearch.matches(live, "实况", zone))
        assertTrue(MediaSearch.matches(live, "动态照片", zone))
        assertTrue(MediaSearch.matches(normal, "图片", zone))
        assertFalse(MediaSearch.matches(video, "图片", zone))
        assertFalse(MediaSearch.matches(normal, "gif", zone))
    }
}
