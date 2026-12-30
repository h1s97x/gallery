package com.zenkit.gallery.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ShareIntentBuilderTest {

    @Test
    fun emptyOrBlankTargetsReturnNull() {
        assertNull(ShareIntentBuilder.build(emptyList()))
        assertNull(ShareIntentBuilder.build(listOf(ShareTarget("   ", "image/jpeg"))))
    }

    @Test
    fun singleTargetUsesSendWithItsMime() {
        val spec = ShareIntentBuilder.build(
            listOf(ShareTarget("content://media/external/images/media/1", "Image/JPEG")),
            title = "分享照片",
        )
        assertEquals(ShareIntentBuilder.ACTION_SEND, spec?.action)
        assertEquals("image/jpeg", spec?.mimeType)
        assertEquals(listOf("content://media/external/images/media/1"), spec?.uris)
        assertEquals("分享照片", spec?.title)
    }

    @Test
    fun multipleSameMimeUsesSendMultipleAndKeepsMime() {
        val spec = ShareIntentBuilder.build(
            listOf(
                ShareTarget("file:///a.jpg", "image/jpeg"),
                ShareTarget("file:///b.jpg", "image/jpeg"),
            ),
        )
        assertEquals(ShareIntentBuilder.ACTION_SEND_MULTIPLE, spec?.action)
        assertEquals("image/jpeg", spec?.mimeType)
        assertEquals(listOf("file:///a.jpg", "file:///b.jpg"), spec?.uris)
        assertEquals(ShareIntentBuilder.DEFAULT_TITLE, spec?.title)
    }

    @Test
    fun mixedMimeFallsBackToWildcard() {
        val spec = ShareIntentBuilder.build(
            listOf(
                ShareTarget("file:///a.jpg", "image/jpeg"),
                ShareTarget("file:///b.mp4", "video/mp4"),
            ),
        )
        assertEquals(ShareIntentBuilder.ACTION_SEND_MULTIPLE, spec?.action)
        assertEquals(ShareIntentBuilder.FALLBACK_MIME, spec?.mimeType)
    }

    @Test
    fun invalidMimeNormalizesToWildcardAndBlankUriIsDropped() {
        assertEquals("*/*", ShareIntentBuilder.normalizeMime(""))
        assertEquals("*/*", ShareIntentBuilder.normalizeMime("image"))
        assertEquals("*/*", ShareIntentBuilder.normalizeMime("image/"))
        assertEquals("*/*", ShareIntentBuilder.normalizeMime("/jpeg"))
        val spec = ShareIntentBuilder.build(
            listOf(
                ShareTarget("", "image/jpeg"),
                ShareTarget("file:///a", "bad"),
            ),
            title = "  ",
        )
        assertEquals(ShareIntentBuilder.ACTION_SEND, spec?.action)
        assertEquals("*/*", spec?.mimeType)
        assertEquals(listOf("file:///a"), spec?.uris)
        assertEquals(ShareIntentBuilder.DEFAULT_TITLE, spec?.title)
    }

    @Test
    fun shareNamingStripsPathsAndFallsBackSafely() {
        assertEquals("photo.jpg", ShareNaming.fileName("../dir/photo.jpg", "image/jpeg", "id"))
        assertEquals("video.mp4", ShareNaming.fileName("C:\\tmp\\video.mp4", "video/mp4", "id"))
        assertEquals("id.jpg", ShareNaming.fileName("..", "image/jpeg", "id"))
        assertEquals("id.png", ShareNaming.fileName(".hidden", "image/png", "id"))
        assertEquals("share.bin", ShareNaming.fileName("  ", "application/octet-stream", ""))
        assertEquals("abc", ShareNaming.safeSegment("a/../b c?", "safe-id"))
    }
}
