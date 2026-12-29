package com.zenkit.gallery.domain

/** 本地可识别的媒体类型分组。 */
enum class MediaTypeGroup(val key: String, val label: String) {
    LIVE("live", "实况照片"),
    GIF("gif", "GIF"),
    PANORAMA("panorama", "全景"),
    ;

    fun items(all: List<MediaItem>): List<MediaItem> = when (this) {
        LIVE -> all.filter { MediaClassifier.isLivePhoto(it) }
        GIF -> all.filter { MediaClassifier.isGif(it) }
        PANORAMA -> all.filter { MediaClassifier.isPanorama(it) }
    }.let { TimelineGrouper.sortNewestFirst(it) }
}

/**
 * 本地媒体类型识别：不依赖网络或第三方库，只根据 MediaStore 字段（MIME、尺寸比例、
 * XMP 动态照片标记、目录名 / 文件名）判断常见类型。
 */
object MediaClassifier {

    /** 全景照片的最小长边 / 短边比例。 */
    const val PANORAMA_RATIO = 2.0

    fun isLivePhoto(item: MediaItem): Boolean = !item.isVideo && item.isMotionPhoto

    fun isGif(item: MediaItem): Boolean =
        !item.isVideo && (
            item.mimeType.equals("image/gif", ignoreCase = true) ||
                item.displayName.endsWith(".gif", ignoreCase = true)
            )

    fun isPanorama(item: MediaItem): Boolean {
        if (item.isVideo || isGif(item)) return false
        if (item.width <= 0 || item.height <= 0) return false
        val ratio = maxOf(item.width, item.height).toDouble() / minOf(item.width, item.height).toDouble()
        return ratio >= PANORAMA_RATIO
    }

    fun isCamera(item: MediaItem): Boolean {
        val bucket = item.bucketName.trim().lowercase()
        return bucket == "camera" || bucket == "dcim"
    }

    /** 截屏 / 录屏：目录名或文件名命中常见系统命名。 */
    fun isScreenshotOrRecording(item: MediaItem): Boolean {
        val where = (item.bucketName + " " + item.relativePath).lowercase()
        if (SCREEN_MARKERS.any { where.contains(it) }) return true
        val name = item.displayName.lowercase()
        return name.startsWith("screenshot") ||
            name.startsWith("screen_shot") ||
            name.startsWith("screenrecord") ||
            name.startsWith("screen_record") ||
            name.startsWith("screenrecorder") ||
            name.startsWith("scr_")
    }

    private val SCREEN_MARKERS = listOf(
        "screenshot",
        "screen_shot",
        "screenrecord",
        "screen_record",
        "screenrecorder",
        "截屏",
        "截图",
        "录屏",
    )
}
