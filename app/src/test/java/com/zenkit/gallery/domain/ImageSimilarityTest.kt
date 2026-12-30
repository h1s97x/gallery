package com.zenkit.gallery.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ImageSimilarityTest {

    private fun gradientGray(width: Int, height: Int, descending: Boolean): IntArray {
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val step = 200 - (x * 200 / (width - 1))
                val gray = if (descending) step else 200 - step
                pixels[y * width + x] = (0xFF shl 24) or (gray shl 16) or (gray shl 8) or gray
            }
        }
        return pixels
    }

    @Test
    fun uniformImageHasZeroHash() {
        val pixels = IntArray(9 * 8) { 0xFF808080.toInt() }
        assertEquals(0L, ImageSimilarity.dHashFromArgb(pixels, 9, 8))
    }

    @Test
    fun brightnessGradientProducesExpectedBits() {
        val descending = ImageSimilarity.dHashFromArgb(gradientGray(9, 8, descending = true), 9, 8)
        val ascending = ImageSimilarity.dHashFromArgb(gradientGray(9, 8, descending = false), 9, 8)
        assertEquals(-1L, descending)
        assertEquals(0L, ascending)
    }

    @Test
    fun largerImageMatchesDownscaledGrid() {
        val small = gradientGray(9, 8, descending = true)
        val large = gradientGray(90, 80, descending = true)
        assertEquals(
            ImageSimilarity.dHashFromArgb(small, 9, 8),
            ImageSimilarity.dHashFromArgb(large, 90, 80),
        )
    }

    @Test
    fun invalidInputsReturnNull() {
        assertNull(ImageSimilarity.dHashFromArgb(IntArray(0), 0, 8))
        assertNull(ImageSimilarity.dHashFromArgb(IntArray(0), 9, 0))
        assertNull(ImageSimilarity.dHashFromArgb(IntArray(10), 9, 8))
        assertNull(ImageSimilarity.dHashFromArgb(IntArray(81), 9, -8))
    }

    @Test
    fun hammingDistanceAndThresholdAreInclusive() {
        assertEquals(0, ImageSimilarity.hammingDistance(0b1010L, 0b1010L))
        assertEquals(2, ImageSimilarity.hammingDistance(0b1010L, 0b0011L))
        assertTrue(ImageSimilarity.isSimilar(0L, 0b1111L, threshold = 4))
        assertFalse(ImageSimilarity.isSimilar(0L, 0b1111L, threshold = 3))
        assertTrue(ImageSimilarity.isSimilar(0xFFFF_FFFFL, 0xFFFF_FF0FL, threshold = 4))
        assertEquals(ImageSimilarity.DEFAULT_THRESHOLD, 10)
    }
}
