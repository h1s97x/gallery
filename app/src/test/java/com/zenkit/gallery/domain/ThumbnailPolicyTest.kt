package com.zenkit.gallery.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThumbnailPolicyTest {

    @Test
    fun noSamplingWhenSourceFitsRequest() {
        assertEquals(1, ThumbnailPolicy.computeInSampleSize(4000, 3000, 4000, 3000))
        assertEquals(1, ThumbnailPolicy.computeInSampleSize(384, 384, 384, 384))
        assertEquals(1, ThumbnailPolicy.computeInSampleSize(1000, 800, 1080, 1080))
    }

    @Test
    fun halvesUntilBothDimensionsStillCoverRequest() {
        assertEquals(2, ThumbnailPolicy.computeInSampleSize(4000, 3000, 1920, 1080))
        assertEquals(2, ThumbnailPolicy.computeInSampleSize(4000, 3000, 1000, 1000))
        assertEquals(4, ThumbnailPolicy.computeInSampleSize(4000, 3000, 800, 600))
        assertEquals(4, ThumbnailPolicy.computeInSampleSize(3000, 4000, 384, 384))
        assertEquals(8, ThumbnailPolicy.computeInSampleSize(12000, 9000, 800, 600))
    }

    @Test
    fun invalidDimensionsReturnOne() {
        assertEquals(1, ThumbnailPolicy.computeInSampleSize(0, 3000, 384, 384))
        assertEquals(1, ThumbnailPolicy.computeInSampleSize(4000, -1, 384, 384))
        assertEquals(1, ThumbnailPolicy.computeInSampleSize(4000, 3000, 0, 384))
        assertEquals(1, ThumbnailPolicy.computeInSampleSize(4000, 3000, 384, -5))
    }

    @Test
    fun sampledResultNeverSmallerThanRequest() {
        val cases = listOf(
            Triple(4000, 3000, 384),
            Triple(1080, 1920, 384),
            Triple(8000, 6000, 1080),
            Triple(640, 480, 384),
        )
        for ((w, h, req) in cases) {
            val sample = ThumbnailPolicy.computeInSampleSize(w, h, req, req)
            assertTrue(sample and (sample - 1) == 0, "采样率必须是 2 的幂")
            assertTrue(w / sample >= req && h / sample >= req, "采样后宽高仍需覆盖请求尺寸")
            assertTrue(
                w / (sample * 2) < req || h / (sample * 2) < req,
                "再放大一级采样就会低于请求尺寸，说明取到了最大可用采样率",
            )
        }
    }
}
