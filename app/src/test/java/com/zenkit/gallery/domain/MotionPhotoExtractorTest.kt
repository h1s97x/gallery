package com.zenkit.gallery.domain

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MotionPhotoExtractorTest {

    private val source = ByteArray(100) { it.toByte() }

    private fun info(offset: Long = 0L, length: Long = 0L) = MotionPhotoInfo(
        isMotionPhoto = true,
        videoOffsetFromEnd = offset,
        videoLength = length,
    )

    @Test
    fun extractsVideoTailBytes() {
        val out = ByteArrayOutputStream()
        val ok = MotionPhotoExtractor.extract(
            input = ByteArrayInputStream(source),
            output = out,
            fileSize = source.size.toLong(),
            info = info(offset = 30L),
        )
        assertTrue(ok)
        assertContentEquals(source.copyOfRange(70, 100), out.toByteArray())
    }

    @Test
    fun honorsExplicitVideoLengthSmallerThanOffset() {
        val out = ByteArrayOutputStream()
        val ok = MotionPhotoExtractor.extract(
            input = ByteArrayInputStream(source),
            output = out,
            fileSize = source.size.toLong(),
            info = info(offset = 40L, length = 20L),
        )
        assertTrue(ok)
        assertContentEquals(source.copyOfRange(60, 80), out.toByteArray())
    }

    @Test
    fun failsWhenStartOffsetBeyondStream() {
        val out = ByteArrayOutputStream()
        val shortInput = ByteArrayInputStream(source.copyOfRange(0, 50))
        val ok = MotionPhotoExtractor.extract(
            input = shortInput,
            output = out,
            fileSize = 100L,
            info = info(offset = 30L),
        )
        assertFalse(ok)
        assertTrue(out.size() == 0)
    }

    @Test
    fun failsWhenVideoLengthTruncated() {
        val out = ByteArrayOutputStream()
        val shortInput = ByteArrayInputStream(source.copyOfRange(0, 80))
        val ok = MotionPhotoExtractor.extract(
            input = shortInput,
            output = out,
            fileSize = 100L,
            info = info(offset = 50L, length = 50L),
        )
        assertFalse(ok)
        assertTrue(out.size() < 50)
    }

    @Test
    fun failsForNonMotionInfo() {
        val out = ByteArrayOutputStream()
        val ok = MotionPhotoExtractor.extract(
            input = ByteArrayInputStream(source),
            output = out,
            fileSize = source.size.toLong(),
            info = MotionPhotoInfo(isMotionPhoto = false, videoOffsetFromEnd = 10L),
        )
        assertFalse(ok)
        assertTrue(out.size() == 0)
    }

    @Test
    fun fallsBackToReadWhenSkipReturnsZero() {
        val noSkipInput = object : InputStream() {
            private val delegate = ByteArrayInputStream(source)

            override fun read(): Int = delegate.read()

            override fun read(b: ByteArray, off: Int, len: Int): Int = delegate.read(b, off, len)

            override fun skip(n: Long): Long = 0L
        }
        val out = ByteArrayOutputStream()
        val ok = MotionPhotoExtractor.extract(
            input = noSkipInput,
            output = out,
            fileSize = source.size.toLong(),
            info = info(offset = 25L),
        )
        assertTrue(ok)
        assertContentEquals(source.copyOfRange(75, 100), out.toByteArray())
    }
}
