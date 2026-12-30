package com.zenkit.gallery.domain

/**
 * 最近删除的纯策略计算：剩余保留天数、过期判定与恢复目标目录。
 */
object TrashPolicy {
    const val RETENTION_DAYS = 30
    const val RETENTION_SECONDS = RETENTION_DAYS * 24L * 60L * 60L
    private const val SECONDS_PER_DAY = 24L * 60L * 60L
    private const val MAX_PATH_LENGTH = 200

    /** 剩余保留天数，向上取整并夹在 0..30；未知/未来删除时间按完整 30 天处理。 */
    fun remainingDays(deletedAtSec: Long, nowSec: Long): Int {
        val elapsed = (nowSec - deletedAtSec).coerceAtLeast(0L)
        val remaining = RETENTION_SECONDS - elapsed
        if (remaining <= 0L) return 0
        return ((remaining + SECONDS_PER_DAY - 1) / SECONDS_PER_DAY).toInt().coerceIn(0, RETENTION_DAYS)
    }

    fun isExpired(deletedAtSec: Long, nowSec: Long): Boolean =
        nowSec - deletedAtSec > RETENTION_SECONDS

    fun fallbackRelativePath(isVideo: Boolean): String =
        if (isVideo) "Movies/GalleryRestore/" else "Pictures/GalleryRestore/"

    /**
     * API 29+ 优先恢复到原相对目录；相对路径缺失、含越级 / 盘符 / 控制字符或 SDK 不支持时
     * 回退到 Pictures/GalleryRestore（视频为 Movies/GalleryRestore）。
     */
    fun restoreRelativePath(original: String, isVideo: Boolean, sdkInt: Int): String {
        val fallback = fallbackRelativePath(isVideo)
        if (sdkInt < 29) return fallback
        val cleaned = original.trim().replace('\\', '/').trimStart('/')
        val segments = cleaned.split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty()) return fallback
        if (segments.any { segment ->
                segment == "." || segment == ".." || segment.contains(':') ||
                    segment.any { ch -> ch < ' ' || ch == '\u007f' }
            }
        ) {
            return fallback
        }
        val normalized = segments.joinToString("/") + "/"
        return if (normalized.length <= MAX_PATH_LENGTH) normalized else fallback
    }

    fun uniqueRestoreName(entry: TrashEntry, taken: Set<String>): String =
        RestoreNaming.uniqueName(entry.displayName, "restored_${entry.id}", taken)
}
