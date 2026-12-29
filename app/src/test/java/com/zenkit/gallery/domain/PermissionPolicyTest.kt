package com.zenkit.gallery.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PermissionPolicyTest {

    @Test
    fun requestedPermissionsByApiLevel() {
        assertEquals(
            listOf(
                PermissionPolicy.READ_MEDIA_IMAGES,
                PermissionPolicy.READ_MEDIA_VIDEO,
                PermissionPolicy.READ_MEDIA_VISUAL_USER_SELECTED,
            ),
            PermissionPolicy.requested(34),
            "Android 14+ 额外声明部分访问权限",
        )
        assertEquals(
            listOf(PermissionPolicy.READ_MEDIA_IMAGES, PermissionPolicy.READ_MEDIA_VIDEO),
            PermissionPolicy.requested(33),
        )
        assertEquals(listOf(PermissionPolicy.READ_EXTERNAL_STORAGE), PermissionPolicy.requested(32))
        assertEquals(listOf(PermissionPolicy.READ_EXTERNAL_STORAGE), PermissionPolicy.requested(26))
    }

    @Test
    fun accessRulesForAndroid14AndAbove() {
        assertTrue(
            PermissionPolicy.hasAccess(
                34,
                setOf(PermissionPolicy.READ_MEDIA_VISUAL_USER_SELECTED),
            ),
            "仅选择的照片也视为可用（部分访问）",
        )
        assertTrue(
            PermissionPolicy.hasAccess(
                34,
                setOf(PermissionPolicy.READ_MEDIA_IMAGES, PermissionPolicy.READ_MEDIA_VIDEO),
            ),
        )
        assertFalse(PermissionPolicy.hasAccess(34, setOf(PermissionPolicy.READ_MEDIA_IMAGES)))
        assertFalse(PermissionPolicy.hasAccess(34, emptySet()))
    }

    @Test
    fun accessRulesForAndroid13() {
        assertTrue(
            PermissionPolicy.hasAccess(
                33,
                setOf(PermissionPolicy.READ_MEDIA_IMAGES, PermissionPolicy.READ_MEDIA_VIDEO),
            ),
        )
        assertFalse(PermissionPolicy.hasAccess(33, setOf(PermissionPolicy.READ_MEDIA_IMAGES)))
        assertFalse(PermissionPolicy.hasAccess(33, setOf(PermissionPolicy.READ_EXTERNAL_STORAGE)))
    }

    @Test
    fun accessRulesForLegacyVersions() {
        assertTrue(
            PermissionPolicy.hasAccess(26, setOf(PermissionPolicy.READ_EXTERNAL_STORAGE)),
        )
        assertTrue(
            PermissionPolicy.hasAccess(32, setOf(PermissionPolicy.READ_EXTERNAL_STORAGE)),
        )
        assertFalse(PermissionPolicy.hasAccess(29, emptySet()))
        assertFalse(PermissionPolicy.hasAccess(32, setOf(PermissionPolicy.READ_MEDIA_IMAGES)))
    }

    @Test
    fun fullAccessExcludesPartialGallerySelection() {
        assertFalse(
            PermissionPolicy.hasFullAccess(34, setOf(PermissionPolicy.READ_MEDIA_VISUAL_USER_SELECTED)),
        )
        assertTrue(
            PermissionPolicy.hasFullAccess(34, setOf(PermissionPolicy.READ_MEDIA_IMAGES, PermissionPolicy.READ_MEDIA_VIDEO)),
        )
        assertTrue(PermissionPolicy.hasFullAccess(28, setOf(PermissionPolicy.READ_EXTERNAL_STORAGE)))
    }

    @Test
    fun accessLevelDistinguishesPartialSelectionOnAndroid14() {
        val partial = setOf(PermissionPolicy.READ_MEDIA_VISUAL_USER_SELECTED)
        val full = setOf(PermissionPolicy.READ_MEDIA_IMAGES, PermissionPolicy.READ_MEDIA_VIDEO)
        assertEquals(AccessLevel.NONE, PermissionPolicy.accessLevel(34, emptySet()))
        assertEquals(AccessLevel.NONE, PermissionPolicy.accessLevel(34, setOf(PermissionPolicy.READ_MEDIA_IMAGES)))
        assertEquals(AccessLevel.PARTIAL, PermissionPolicy.accessLevel(34, partial))
        assertEquals(AccessLevel.PARTIAL, PermissionPolicy.accessLevel(34, setOf(PermissionPolicy.READ_MEDIA_IMAGES) + partial))
        assertEquals(AccessLevel.FULL, PermissionPolicy.accessLevel(34, full))
        assertTrue(PermissionPolicy.hasPartialAccess(34, partial))
        assertFalse(PermissionPolicy.hasPartialAccess(34, full))
        assertFalse(PermissionPolicy.hasPartialAccess(34, emptySet()))

        assertEquals(AccessLevel.FULL, PermissionPolicy.accessLevel(33, full))
        assertEquals(AccessLevel.NONE, PermissionPolicy.accessLevel(33, partial))
        assertEquals(AccessLevel.FULL, PermissionPolicy.accessLevel(26, setOf(PermissionPolicy.READ_EXTERNAL_STORAGE)))
        assertEquals(AccessLevel.NONE, PermissionPolicy.accessLevel(26, emptySet()))
    }

    @Test
    fun deleteCapabilityRequiresAndroid11() {
        assertFalse(DeleteCapability.supportsSystemDelete(26))
        assertFalse(DeleteCapability.supportsSystemDelete(29))
        assertTrue(DeleteCapability.supportsSystemDelete(30))
        assertTrue(DeleteCapability.supportsSystemDelete(36))
    }
}
