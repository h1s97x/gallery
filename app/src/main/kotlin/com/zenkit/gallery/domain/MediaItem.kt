package com.zenkit.gallery.domain

/**
 * 一条本地媒体记录（图片或视频），对应 MediaStore.Files 中的一行。
 * 纯 Kotlin 数据类，不依赖 Android。
 */
data class MediaItem(
    val id: Long,
    val isVideo: Boolean,
    val displayName: String,
    val mimeType: String,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val bucketId: Long,
    val bucketName: String,
    val relativePath: String,
    /** 拍摄时间（毫秒，来自 MediaStore DATE_TAKEN）；未知时为 0。 */
    val dateTakenMs: Long = 0L,
    /** 是否为实况照片 / 动态照片（来自 MediaStore XMP 中的 MotionPhoto / MicroVideo 标记）。 */
    val isMotionPhoto: Boolean = false,
    /** 动态照片内嵌视频起点距文件末尾的字节数；0 表示未解析到或未知。 */
    val motionVideoOffset: Long = 0L,
    /** 动态照片内嵌视频的显式长度；0 表示未知（以偏移量为准）。 */
    val motionVideoLength: Long = 0L,
) {
    /** 时间线分组与排序使用的秒级时间：优先拍摄时间，缺失时回退到入库时间 date_added。 */
    val timelineSec: Long
        get() = if (dateTakenMs > 0L) dateTakenMs / 1000L else dateAddedSec

    /** 对应的 MediaStore content URI，用于缩略图、解码与删除请求。 */
    val contentUri: String
        get() = if (isVideo) {
            "content://media/external/video/media/$id"
        } else {
            "content://media/external/images/media/$id"
        }

    /** 面向用户的相册名（对常见英文目录名做中文映射）。 */
    val albumLabel: String
        get() = BucketLabels.displayName(bucketName)

    val pixelCount: Long
        get() = if (width > 0 && height > 0) width.toLong() * height.toLong() else 0L
}
