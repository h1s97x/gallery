package com.zenkit.gallery.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class RestoreNamingTest {

    @Test
    fun keepsOriginalNameWhenNoConflict() {
        assertEquals("IMG_001.jpg", RestoreNaming.uniqueName("IMG_001.jpg", "fallback", emptySet()))
    }

    @Test
    fun appendsIndexBeforeExtensionOnConflict() {
        assertEquals(
            "IMG_001 (1).jpg",
            RestoreNaming.uniqueName("IMG_001.jpg", "fallback", setOf("IMG_001.jpg")),
        )
        assertEquals(
            "IMG_001 (2).jpg",
            RestoreNaming.uniqueName(
                "IMG_001.jpg",
                "fallback",
                setOf("IMG_001.jpg", "IMG_001 (1).jpg"),
            ),
        )
        assertEquals(
            "IMG_001 (3).jpg",
            RestoreNaming.uniqueName(
                "IMG_001.jpg",
                "fallback",
                setOf("IMG_001.jpg", "IMG_001 (1).jpg", "IMG_001 (2).jpg"),
            ),
        )
    }

    @Test
    fun preservesCompoundExtensionAndNameWithoutExtension() {
        assertEquals(
            "backup.tar (1).gz",
            RestoreNaming.uniqueName("backup.tar.gz", "fallback", setOf("backup.tar.gz")),
        )
        assertEquals(
            "clip (1)",
            RestoreNaming.uniqueName("clip", "fallback", setOf("clip")),
        )
        assertEquals(
            ".hidden (1)",
            RestoreNaming.uniqueName(".hidden", "fallback", setOf(".hidden")),
            "仅前导点的隐藏文件按无扩展名处理",
        )
        assertEquals(
            "trailing. (1)",
            RestoreNaming.uniqueName("trailing.", "fallback", setOf("trailing.")),
        )
    }

    @Test
    fun conflictCheckIsCaseInsensitive() {
        assertEquals(
            "Photo (1).JPG",
            RestoreNaming.uniqueName("Photo.JPG", "fallback", setOf("photo.jpg")),
        )
        assertEquals(
            "photo (2).jpg",
            RestoreNaming.uniqueName(
                "photo.jpg",
                "fallback",
                setOf("PHOTO.JPG", "Photo (1).jpg"),
            ),
        )
    }

    @Test
    fun blankNameUsesFallbackAndStripsPathSeparators() {
        assertEquals(
            "restored_p-1",
            RestoreNaming.uniqueName("  ", "restored_p-1", emptySet()),
        )
        assertEquals(
            "restored_p-1 (1)",
            RestoreNaming.uniqueName("", "restored_p-1", setOf("restored_p-1")),
        )
        assertEquals(
            "IMG_2.jpg",
            RestoreNaming.uniqueName("DCIM/Camera/IMG_2.jpg", "fallback", emptySet()),
        )
        assertEquals(
            "IMG_3.jpg",
            RestoreNaming.uniqueName("DCIM\\Camera\\IMG_3.jpg", "fallback", emptySet()),
        )
    }

    @Test
    fun batchSequentialNamingAvoidsDuplicates() {
        val taken = mutableSetOf<String>()
        val names = listOf("a.jpg", "a.jpg", "A.JPG", "b.png").map { raw ->
            RestoreNaming.uniqueName(raw, "fallback", taken).also { taken += it }
        }
        assertEquals(listOf("a.jpg", "a (1).jpg", "A (2).JPG", "b.png"), names)
    }
}
