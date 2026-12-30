package com.zenkit.gallery.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AlbumEditPolicyTest {

    @Test
    fun validateNameRejectsBlankAndIllegalCharacters() {
        assertNotNull(AlbumEditPolicy.validateName("  "))
        assertNotNull(AlbumEditPolicy.validateName("a/b"))
        assertNotNull(AlbumEditPolicy.validateName("旅*行"))
        assertNotNull(AlbumEditPolicy.validateName(".."))
        assertNotNull(AlbumEditPolicy.validateName("名字."))
        assertNotNull(AlbumEditPolicy.validateName("x".repeat(AlbumEditPolicy.MAX_NAME_LENGTH + 1)))
        assertNull(AlbumEditPolicy.validateName(" 旅行 2026 "))
    }

    @Test
    fun targetRelativePathForRenameKeepsTopLevelDirectory() {
        assertEquals(
            "DCIM/旅行/",
            AlbumEditPolicy.targetRelativePath("DCIM/Camera/", isVideo = false, albumName = "旅行", rename = true),
        )
        assertEquals(
            "Movies/旅行/",
            AlbumEditPolicy.targetRelativePath("", isVideo = true, albumName = "旅行", rename = true),
        )
        assertEquals(
            "Pictures/旅行/",
            AlbumEditPolicy.targetRelativePath("Camera/", isVideo = false, albumName = "旅行", rename = true),
        )
    }

    @Test
    fun targetRelativePathForMoveUsesTypeDirectory() {
        assertEquals(
            "Pictures/旅行/",
            AlbumEditPolicy.targetRelativePath("DCIM/Camera/", isVideo = false, albumName = " 旅行 ", rename = false),
        )
        assertEquals(
            "Movies/旅行/",
            AlbumEditPolicy.targetRelativePath("DCIM/Camera/", isVideo = true, albumName = "旅行", rename = false),
        )
    }

    @Test
    fun mergePlaceholdersAddsEmptyAlbumsAndHidesRealOnes() {
        val real = listOf(
            Album(
                bucketId = 1L,
                name = "相机",
                rawName = "Camera",
                itemCount = 3,
                coverId = 9L,
                coverIsVideo = false,
                latestDateSec = 500L,
            ),
        )
        val merged = AlbumEditPolicy.mergePlaceholders(real, listOf("旅行", "旅行", "  ", "Camera"), AlbumSort.RECENT)
        assertEquals(listOf("相机", "旅行"), merged.map { it.name })
        assertEquals(AlbumEditPolicy.placeholderBucketId("旅行"), merged.first { it.name == "旅行" }.bucketId)
        assertTrue(merged.first { it.name == "旅行" }.bucketId < 0L)
        assertEquals(0, merged.first { it.name == "旅行" }.itemCount)
    }

    @Test
    fun customAlbumCodecDropsBlankAndDuplicates() {
        val encoded = AlbumEditPolicy.encodeCustomAlbums(listOf(" 旅行 ", "旅行", "", "家庭"))
        assertEquals("旅行\n家庭", encoded)
        assertEquals(listOf("旅行", "家庭"), AlbumEditPolicy.parseCustomAlbums(encoded))
        assertTrue(AlbumEditPolicy.parseCustomAlbums(null).isEmpty())
    }
}
