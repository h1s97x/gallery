package com.zenkit.gallery.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TrashPolicyTest {

    @Test
    fun remainingDaysBoundaries() {
        val now = 10_000_000L
        val day = 86_400L
        assertEquals(30, TrashPolicy.remainingDays(now, now))
        assertEquals(30, TrashPolicy.remainingDays(now + 500, now))
        assertEquals(29, TrashPolicy.remainingDays(now - day, now))
        assertEquals(1, TrashPolicy.remainingDays(now - 29 * day, now))
        assertEquals(1, TrashPolicy.remainingDays(now - (30 * day - 1), now))
        assertEquals(0, TrashPolicy.remainingDays(now - 30 * day, now))
        assertEquals(0, TrashPolicy.remainingDays(now - 31 * day, now))
        assertEquals(30, TrashPolicy.remainingDays(now - 5_000, now))
        assertEquals(29, TrashPolicy.remainingDays(now - day - 1, now))
    }

    @Test
    fun expiryIsStrictlyBeyondRetention() {
        val now = 10_000_000L
        val ttl = TrashPolicy.RETENTION_SECONDS
        assertFalse(TrashPolicy.isExpired(now - ttl, now))
        assertFalse(TrashPolicy.isExpired(now - ttl + 1, now))
        assertTrue(TrashPolicy.isExpired(now - ttl - 1, now))
        assertFalse(TrashPolicy.isExpired(now + 10, now))
    }

    @Test
    fun fallbackRelativePathDependsOnMediaType() {
        assertEquals("Pictures/GalleryRestore/", TrashPolicy.fallbackRelativePath(false))
        assertEquals("Movies/GalleryRestore/", TrashPolicy.fallbackRelativePath(true))
    }

    @Test
    fun restoreRelativePathPreservesOriginalDirectoryOnApi29Plus() {
        assertEquals("DCIM/Camera/", TrashPolicy.restoreRelativePath("DCIM/Camera/", false, 29))
        assertEquals("DCIM/Camera/", TrashPolicy.restoreRelativePath("DCIM/Camera", false, 34))
        assertEquals("DCIM/Camera/", TrashPolicy.restoreRelativePath("/DCIM\\Camera//", false, 36))
        assertEquals("Pictures/WeiXin/", TrashPolicy.restoreRelativePath(" Pictures/WeiXin/ ", false, 33))
        assertEquals("DCIM/Camera/", TrashPolicy.restoreRelativePath("DCIM/Camera/", true, 36))
        assertEquals("Movies/GalleryRestore/", TrashPolicy.restoreRelativePath("", true, 36))
    }

    @Test
    fun restoreRelativePathFallsBackForOldSdkInvalidOrEmptyPaths() {
        assertEquals("Pictures/GalleryRestore/", TrashPolicy.restoreRelativePath("DCIM/Camera/", false, 28))
        assertEquals("Movies/GalleryRestore/", TrashPolicy.restoreRelativePath("Movies/Foo/", true, 28))
        assertEquals("Pictures/GalleryRestore/", TrashPolicy.restoreRelativePath("", false, 33))
        assertEquals("Pictures/GalleryRestore/", TrashPolicy.restoreRelativePath("/", false, 33))
        assertEquals("Pictures/GalleryRestore/", TrashPolicy.restoreRelativePath("DCIM/../Secret/", false, 33))
        assertEquals("Pictures/GalleryRestore/", TrashPolicy.restoreRelativePath("DCIM/./Camera/", false, 33))
        assertEquals("Pictures/GalleryRestore/", TrashPolicy.restoreRelativePath("C:DCIM/Camera/", false, 33))
        assertEquals("Pictures/GalleryRestore/", TrashPolicy.restoreRelativePath("DCIM/Bad\u0001Name/", false, 33))
        assertEquals("Pictures/GalleryRestore/", TrashPolicy.restoreRelativePath("a/".repeat(120), false, 33))
    }

    @Test
    fun uniqueRestoreNameAvoidsDuplicatesAndKeepsPathOut() {
        val entry = TrashEntry(
            id = "e1",
            sourceId = 1,
            displayName = "IMG_1.jpg",
            mimeType = "image/jpeg",
            isVideo = false,
            width = 1,
            height = 1,
            durationMs = 0,
            sizeBytes = 10,
            deletedAtSec = 1_000,
            relativePath = "DCIM/Camera/",
        )
        assertEquals("IMG_1.jpg", TrashPolicy.uniqueRestoreName(entry, emptySet()))
        assertEquals("IMG_1 (1).jpg", TrashPolicy.uniqueRestoreName(entry, setOf("img_1.jpg")))
        assertEquals(
            "IMG_1 (2).jpg",
            TrashPolicy.uniqueRestoreName(entry, setOf("IMG_1.jpg", "IMG_1 (1).jpg")),
        )
        val blank = entry.copy(displayName = "  ", id = "abc")
        assertEquals("restored_abc", TrashPolicy.uniqueRestoreName(blank, emptySet()))
        val pathName = entry.copy(displayName = "DCIM/Camera/OTHER.jpg")
        assertEquals("OTHER.jpg", TrashPolicy.uniqueRestoreName(pathName, emptySet()))
    }
}
