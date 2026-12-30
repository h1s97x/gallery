package com.zenkit.gallery.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MotionPhotoParserTest {

    private val pixelXmp = """
        <rdf:Description GCamera:MotionPhoto="1" GCamera:MotionPhotoPresentationTimestampUs="12345">
          <Container:Directory>
            <rdf:Seq>
              <rdf:li rdf:parseType="Resource">
                <Container:Item Item:Mime="image/jpeg" Item:Semantic="Primary" Item:Length="0" Item:Padding="0"/>
              </rdf:li>
              <rdf:li rdf:parseType="Resource">
                <Container:Item Item:Semantic="MotionPhoto" Item:Length="54321" Item:Mime="video/mp4"/>
              </rdf:li>
            </rdf:Seq>
          </Container:Directory>
        </rdf:Description>
    """.trimIndent()

    private val microVideoXmp = """
        <rdf:Description GCamera:MicroVideo="1" GCamera:MicroVideoVersion="1"
          GCamera:MicroVideoOffset="6000" GCamera:MicroVideoPresentationTimestampUs="500000"/>
    """.trimIndent()

    @Test
    fun parsesPixelContainerDirectoryMetadata() {
        val info = MotionPhotoParser.parse(pixelXmp)
        assertTrue(info.isMotionPhoto)
        assertEquals(0L, info.videoOffsetFromEnd)
        assertEquals(54321L, info.videoLength)
        assertEquals(12345L, info.presentationTimestampUs)

        val range = MotionPhotoParser.videoRange(fileSize = 100_000L, info = info)
        assertEquals(MotionVideoRange(startOffset = 45_679L, length = 54_321L), range)
    }

    @Test
    fun parsesMicroVideoOffsetMetadata() {
        val info = MotionPhotoParser.parse(microVideoXmp)
        assertTrue(info.isMotionPhoto)
        assertEquals(6000L, info.videoOffsetFromEnd)
        assertEquals(0L, info.videoLength)
        assertEquals(500_000L, info.presentationTimestampUs)

        val range = MotionPhotoParser.videoRange(fileSize = 20_000L, info = info)
        assertEquals(MotionVideoRange(startOffset = 14_000L, length = 6000L), range)
    }

    @Test
    fun explicitLengthSmallerThanOffsetTrimsPadding() {
        val info = MotionPhotoInfo(
            isMotionPhoto = true,
            videoOffsetFromEnd = 8000L,
            videoLength = 7800L,
        )
        val range = MotionPhotoParser.videoRange(fileSize = 10_000L, info = info)
        assertEquals(MotionVideoRange(startOffset = 2000L, length = 7800L), range)
    }

    @Test
    fun ignoresNonMotionOrDisabledXmp() {
        assertFalse(MotionPhotoParser.looksLikeMotionPhoto(""))
        assertFalse(MotionPhotoParser.looksLikeMotionPhoto("""<rdf:Description GCamera:Foo="1"/>"""))
        assertFalse(MotionPhotoParser.looksLikeMotionPhoto("""<rdf:Description GCamera:MotionPhoto="0"/>"""))
        assertFalse(MotionPhotoParser.parse("""<rdf:Description GCamera:MotionPhoto="0"/>""").isMotionPhoto)
        assertTrue(MotionPhotoParser.looksLikeMotionPhoto(microVideoXmp))
    }

    @Test
    fun rejectsInvalidVideoRanges() {
        val offset = MotionPhotoInfo(isMotionPhoto = true, videoOffsetFromEnd = 6000L)
        assertNull(MotionPhotoParser.videoRange(fileSize = 5000L, info = offset))
        assertNull(MotionPhotoParser.videoRange(fileSize = 0L, info = offset))
        assertNull(MotionPhotoParser.videoRange(fileSize = 100L, info = MotionPhotoInfo(isMotionPhoto = true)))
        assertNull(
            MotionPhotoParser.videoRange(
                fileSize = 100L,
                info = MotionPhotoInfo(isMotionPhoto = false, videoOffsetFromEnd = 10L),
            ),
        )
    }
}
