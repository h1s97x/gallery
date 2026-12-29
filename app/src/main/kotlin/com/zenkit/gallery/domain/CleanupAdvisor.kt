package com.zenkit.gallery.domain

/** 清理建议页的分组标签。 */
enum class CleanupTab(val label: String) {
    BIG_FILES("大文件"),
    DUPLICATES("重复"),
    SCREENSHOTS("截图"),
}

/** 一组重复媒体：按最新一项保留，其余可删除。 */
data class DuplicateGroup(
    val signature: String,
    val items: List<MediaItem>,
) {
    /** 建议保留第一项（最新），其余视为重复可删。 */
    val removable: List<MediaItem> get() = items.drop(1)
    val reclaimableBytes: Long get() = removable.sumOf { it.sizeBytes }
}

/** 一次清理分析的完整结果。 */
data class CleanupSuggestions(
    val bigFiles: List<MediaItem> = emptyList(),
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val screenshots: List<MediaItem> = emptyList(),
) {
    val bigFileBytes: Long get() = bigFiles.sumOf { it.sizeBytes }
    val duplicateReclaimableBytes: Long get() = duplicateGroups.sumOf { it.reclaimableBytes }
    val screenshotBytes: Long get() = screenshots.sumOf { it.sizeBytes }
    val duplicateRemovable: List<MediaItem> get() = duplicateGroups.flatMap { it.removable }
}

/** 纯本地清理建议：大文件、重复项（同大小 / 分辨率 / 时长 / 类型）与截图录屏。 */
object CleanupAdvisor {

    const val BIG_FILE_BYTES = 20L * 1024 * 1024

    fun analyze(items: List<MediaItem>): CleanupSuggestions {
        if (items.isEmpty()) return CleanupSuggestions()
        val sorted = TimelineGrouper.sortNewestFirst(items)
        val bigFiles = sorted
            .filter { it.sizeBytes >= BIG_FILE_BYTES }
            .sortedWith(compareByDescending<MediaItem> { it.sizeBytes }.thenByDescending { it.id })
        val groups = LinkedHashMap<String, MutableList<MediaItem>>()
        for (item in sorted) {
            if (item.sizeBytes <= 0L) continue
            val sig = signature(item)
            groups.getOrPut(sig) { ArrayList() }.add(item)
        }
        val duplicateGroups = groups
            .filterValues { it.size >= 2 }
            .map { (sig, list) -> DuplicateGroup(sig, list) }
            .sortedWith(compareByDescending<DuplicateGroup> { it.reclaimableBytes }.thenBy { it.signature })
        val screenshots = sorted.filter { MediaClassifier.isScreenshotOrRecording(it) }
        return CleanupSuggestions(
            bigFiles = bigFiles,
            duplicateGroups = duplicateGroups,
            screenshots = screenshots,
        )
    }

    private fun signature(item: MediaItem): String {
        val durationBucket = if (item.isVideo) item.durationMs / 1000L else 0L
        return "${item.sizeBytes}:${item.width}x${item.height}:$durationBucket:${if (item.isVideo) "v" else "i"}"
    }
}
