package com.zenkit.gallery.domain

import com.zenkit.gallery.sampleItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MediaClassifierTest {

    private fun jpg(id: Long, name: String = "IMG_$id.jpg", w: Int = 4000, h: Int = 3000, bucket: String = "Camera") =
        sampleItem(id = id, name = name, width = w, height = h, bucketName = bucket)

    @Test
    fun livePhotoNeedsMotionFlagOnImage() {
        val live = sampleItem(1, isMotionPhoto = true, name = "MVIMG_1.jpg")
        val normal = jpg(2)
        val videoWithFlag = sampleItem(3, isVideo = true, isMotionPhoto = true)
        assertTrue(MediaClassifier.isLivePhoto(live))
        assertFalse(MediaClassifier.isLivePhoto(normal))
        assertFalse(MediaClassifier.isLivePhoto(videoWithFlag))
        assertEquals(listOf(live), MediaTypeGroup.LIVE.items(listOf(live, normal, videoWithFlag)))
    }

    @Test
    fun gifMatchesMimeOrExtension() {
        val byMime = sampleItem(1, mimeType = "image/gif")
        val byName = sampleItem(2, name = "anim.GIF")
        val normal = jpg(3)
        assertTrue(MediaClassifier.isGif(byMime))
        assertTrue(MediaClassifier.isGif(byName))
        assertFalse(MediaClassifier.isGif(normal))
        assertEquals(listOf(2L, 1L), MediaTypeGroup.GIF.items(listOf(byMime, byName, normal)).map { it.id })
    }

    @Test
    fun panoramaNeedsWideRatioAndSkipsGifAndVideo() {
        val pano = jpg(1, w = 8000, h = 3000)
        val edge = jpg(2, w = 4000, h = 2000) // 比例恰好 2.0
        val normal = jpg(3, w = 4000, h = 3000)
        val gifWide = sampleItem(4, mimeType = "image/gif", width = 8000, height = 3000)
        val videoWide = sampleItem(5, isVideo = true, width = 8000, height = 3000)
        assertTrue(MediaClassifier.isPanorama(pano))
        assertTrue(MediaClassifier.isPanorama(edge))
        assertFalse(MediaClassifier.isPanorama(normal))
        assertFalse(MediaClassifier.isPanorama(gifWide))
        assertFalse(MediaClassifier.isPanorama(videoWide))
        assertEquals(listOf(2L, 1L), MediaTypeGroup.PANORAMA.items(listOf(pano, edge, normal)).map { it.id })
    }

    @Test
    fun cameraBucketDetectedByBucketName() {
        assertTrue(MediaClassifier.isCamera(sampleItem(1, bucketName = "Camera")))
        assertTrue(MediaClassifier.isCamera(sampleItem(2, bucketName = "DCIM")))
        assertFalse(MediaClassifier.isCamera(sampleItem(3, bucketName = "Pictures")))
        val items = listOf(sampleItem(4, bucketName = "Camera"), sampleItem(5, bucketName = "WeiXin"))
        assertEquals(listOf(4L), PinnedAlbum.CAMERA.items(items, emptySet()).map { it.id })
    }

    @Test
    fun screenshotOrRecordingByBucketOrName() {
        val inFolder = sampleItem(1, bucketName = "Screenshots")
        val byName = sampleItem(2, bucketName = "Pictures", name = "Screenshot_20261228.png")
        val recording = sampleItem(3, isVideo = true, bucketName = "Pictures", name = "ScreenRecord_1.mp4")
        val chinese = sampleItem(4, bucketName = "截屏")
        val normal = jpg(5)
        assertTrue(MediaClassifier.isScreenshotOrRecording(inFolder))
        assertTrue(MediaClassifier.isScreenshotOrRecording(byName))
        assertTrue(MediaClassifier.isScreenshotOrRecording(recording))
        assertTrue(MediaClassifier.isScreenshotOrRecording(chinese))
        assertFalse(MediaClassifier.isScreenshotOrRecording(normal))
        val items = listOf(inFolder, byName, recording, chinese, normal)
        assertEquals(listOf(4L, 3L, 2L, 1L), PinnedAlbum.SCREENSHOTS.items(items, emptySet()).map { it.id })
    }
}
