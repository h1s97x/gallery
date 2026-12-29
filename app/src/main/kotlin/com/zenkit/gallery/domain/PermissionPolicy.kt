package com.zenkit.gallery.domain

/**
 * 相册读取权限策略：
 * - Android 13（API 33）+：READ_MEDIA_IMAGES + READ_MEDIA_VIDEO
 * - Android 14（API 34）+：额外声明 READ_MEDIA_VISUAL_USER_SELECTED，支持「仅选择的照片」部分授权
 * - 旧版：READ_EXTERNAL_STORAGE
 */
/** 媒体读取权限的实际级别：无权限 / 仅部分照片（Android 14+ 用户在选择器里勾选）/ 完整访问。 */
enum class AccessLevel { NONE, PARTIAL, FULL }

object PermissionPolicy {
    const val READ_MEDIA_IMAGES = "android.permission.READ_MEDIA_IMAGES"
    const val READ_MEDIA_VIDEO = "android.permission.READ_MEDIA_VIDEO"
    const val READ_MEDIA_VISUAL_USER_SELECTED = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
    const val READ_EXTERNAL_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"

    fun requested(sdkInt: Int): List<String> = when {
        sdkInt >= 34 -> listOf(READ_MEDIA_IMAGES, READ_MEDIA_VIDEO, READ_MEDIA_VISUAL_USER_SELECTED)
        sdkInt >= 33 -> listOf(READ_MEDIA_IMAGES, READ_MEDIA_VIDEO)
        else -> listOf(READ_EXTERNAL_STORAGE)
    }

    fun hasAccess(sdkInt: Int, granted: Set<String>): Boolean = when {
        sdkInt >= 34 ->
            READ_MEDIA_VISUAL_USER_SELECTED in granted ||
                (READ_MEDIA_IMAGES in granted && READ_MEDIA_VIDEO in granted)
        sdkInt >= 33 -> READ_MEDIA_IMAGES in granted && READ_MEDIA_VIDEO in granted
        else -> READ_EXTERNAL_STORAGE in granted
    }

    fun hasFullAccess(sdkInt: Int, granted: Set<String>): Boolean = when {
        sdkInt >= 33 -> READ_MEDIA_IMAGES in granted && READ_MEDIA_VIDEO in granted
        else -> READ_EXTERNAL_STORAGE in granted
    }

    /** 区分「未授权 / 仅所选照片部分访问 / 完整访问」三档，供界面提示与「管理所选照片」入口使用。 */
    fun accessLevel(sdkInt: Int, granted: Set<String>): AccessLevel = when {
        !hasAccess(sdkInt, granted) -> AccessLevel.NONE
        hasFullAccess(sdkInt, granted) -> AccessLevel.FULL
        else -> AccessLevel.PARTIAL
    }

    fun hasPartialAccess(sdkInt: Int, granted: Set<String>): Boolean =
        accessLevel(sdkInt, granted) == AccessLevel.PARTIAL
}

/** 删除能力判断：Android 11（API 30）+ 才支持 MediaStore.createDeleteRequest 系统确认删除。 */
object DeleteCapability {
    const val MIN_SDK_FOR_SYSTEM_DELETE = 30

    fun supportsSystemDelete(sdkInt: Int): Boolean = sdkInt >= MIN_SDK_FOR_SYSTEM_DELETE
}
