package com.zenkit.gallery.domain

/** 从 XMP 中解析出的动态照片（实况照片）信息；无法解析偏移量时仍保留识别标记。 */
data class MotionPhotoInfo(
    val isMotionPhoto: Boolean = false,
    /** 嵌入视频起点距文件末尾的字节数（GCamera:MicroVideoOffset / MotionPhotoOffset）。 */
    val videoOffsetFromEnd: Long = 0L,
    /** 嵌入视频的显式字节长度（Container:Directory 中 video/mp4 条目的 Item:Length）；未知为 0。 */
    val videoLength: Long = 0L,
    /** 嵌入视频对应的呈现时间戳，单位微秒；未知为 0。 */
    val presentationTimestampUs: Long = 0L,
)

/** 嵌入视频在文件中的字节区间。 */
data class MotionVideoRange(
    val startOffset: Long,
    val length: Long,
)

/**
 * 解析 Android Motion Photo / 实况照片的 XMP 元数据（纯 Kotlin，可单测）。
 * 兼容常见两种写法：
 * - GCamera:MotionPhoto="1" + Container:Directory 中 video/mp4 的 Item:Length
 * - GCamera:MicroVideo="1" + GCamera:MicroVideoOffset="..."
 */
object MotionPhotoParser {

    private val flagRegex = Regex(
        pattern = """(?:GCamera:)?(?:MotionPhoto|MicroVideo)\s*=\s*["'](?:1|true)["']""",
        option = RegexOption.IGNORE_CASE,
    )

    private val offsetRegex = Regex(
        pattern = """(?:GCamera:)?(?:MicroVideoOffset|MotionPhotoOffset)\s*=\s*["'](\d+)["']""",
        option = RegexOption.IGNORE_CASE,
    )

    private val timestampRegex = Regex(
        pattern = """(?:GCamera:)?(?:MicroVideoPresentationTimestampUs|MotionPhotoPresentationTimestampUs)""" +
            """\s*=\s*["'](-?\d+)["']""",
        option = RegexOption.IGNORE_CASE,
    )

    private val itemTagRegex = Regex(
        pattern = """<(?:Container:)?Item\b[^>]*>""",
        option = RegexOption.IGNORE_CASE,
    )

    private val videoMimeRegex = Regex(
        pattern = """Item:Mime\s*=\s*["']video/mp4["']""",
        option = RegexOption.IGNORE_CASE,
    )

    private val itemLengthRegex = Regex(
        pattern = """Item:Length\s*=\s*["'](\d+)["']""",
        option = RegexOption.IGNORE_CASE,
    )

    fun parse(xmp: String): MotionPhotoInfo {
        if (xmp.isBlank()) return MotionPhotoInfo()
        val isMotion = flagRegex.containsMatchIn(xmp)
        if (!isMotion) return MotionPhotoInfo()
        val offset = offsetRegex.find(xmp)?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?.takeIf { it > 0L } ?: 0L
        val length = itemTagRegex.findAll(xmp)
            .firstOrNull { videoMimeRegex.containsMatchIn(it.value) }
            ?.let { tag -> itemLengthRegex.find(tag.value)?.groupValues?.getOrNull(1)?.toLongOrNull() }
            ?.takeIf { it > 0L } ?: 0L
        val timestamp = timestampRegex.find(xmp)?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?.coerceAtLeast(0L) ?: 0L
        return MotionPhotoInfo(
            isMotionPhoto = true,
            videoOffsetFromEnd = offset,
            videoLength = length,
            presentationTimestampUs = timestamp,
        )
    }

    fun looksLikeMotionPhoto(xmp: String): Boolean = parse(xmp).isMotionPhoto

    /**
     * 结合文件大小计算嵌入视频的起止区间：
     * 优先使用距末尾偏移量，缺失时回退到显式视频长度；区间非法时返回 null。
     */
    fun videoRange(fileSize: Long, info: MotionPhotoInfo): MotionVideoRange? {
        if (!info.isMotionPhoto || fileSize <= 0L) return null
        val tailBytes = when {
            info.videoOffsetFromEnd > 0L -> info.videoOffsetFromEnd
            info.videoLength > 0L -> info.videoLength
            else -> return null
        }
        if (tailBytes > fileSize) return null
        val length = if (info.videoLength in 1..tailBytes) info.videoLength else tailBytes
        if (length <= 0L) return null
        return MotionVideoRange(startOffset = fileSize - tailBytes, length = length)
    }
}
