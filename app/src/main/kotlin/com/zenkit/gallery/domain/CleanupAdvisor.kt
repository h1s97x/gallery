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

/** 一组画面相似的照片：第一项保留（默认分辨率最高），其余可删。 */
data class SimilarGroup(
    val items: List<MediaItem>,
) {
    val removable: List<MediaItem> get() = items.drop(1)
    val reclaimableBytes: Long get() = removable.sumOf { it.sizeBytes }
}

/** 一次清理分析的完整结果。 */
data class CleanupSuggestions(
    val bigFiles: List<MediaItem> = emptyList(),
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val screenshots: List<MediaItem> = emptyList(),
    val similarGroups: List<SimilarGroup> = emptyList(),
) {
    val bigFileBytes: Long get() = bigFiles.sumOf { it.sizeBytes }
    val duplicateReclaimableBytes: Long get() = duplicateGroups.sumOf { it.reclaimableBytes }
    val similarReclaimableBytes: Long get() = similarGroups.sumOf { it.reclaimableBytes }
    val screenshotBytes: Long get() = screenshots.sumOf { it.sizeBytes }
    val duplicateRemovable: List<MediaItem> get() = duplicateGroups.flatMap { it.removable }
    val similarRemovable: List<MediaItem> get() = similarGroups.flatMap { it.removable }
}

/**
 * 纯本地清理建议：大文件、重复项、相似照片与截图录屏。
 * - 重复项：提供 SHA-256 指纹时按同大小候选分组后按内容哈希判重；无指纹时退回旧的元数据签名。
 * - 相似照片：对非重复图片用 dHash 汉明距离聚类，默认保留分辨率最高项。
 */
object CleanupAdvisor {

    const val BIG_FILE_BYTES = 20L * 1024 * 1024

    fun analyze(
        items: List<MediaItem>,
        fingerprints: Map<Long, MediaFingerprint> = emptyMap(),
        similarityThreshold: Int = ImageSimilarity.DEFAULT_THRESHOLD,
    ): CleanupSuggestions {
        if (items.isEmpty()) return CleanupSuggestions()
        val sorted = TimelineGrouper.sortNewestFirst(items)
        val bigFiles = sorted
            .filter { it.sizeBytes >= BIG_FILE_BYTES }
            .sortedWith(compareByDescending<MediaItem> { it.sizeBytes }.thenByDescending { it.id })
        val duplicateGroups = duplicateGroups(sorted, fingerprints)
        val exactIds = duplicateGroups.flatMapTo(HashSet()) { group -> group.items.map { it.id } }
        val similarGroups = similarGroups(sorted, fingerprints, similarityThreshold, exactIds)
        val screenshots = sorted.filter { MediaClassifier.isScreenshotOrRecording(it) }
        return CleanupSuggestions(
            bigFiles = bigFiles,
            duplicateGroups = duplicateGroups,
            screenshots = screenshots,
            similarGroups = similarGroups,
        )
    }

    private fun duplicateGroups(
        sorted: List<MediaItem>,
        fingerprints: Map<Long, MediaFingerprint>,
    ): List<DuplicateGroup> {
        val sizeGroups = sorted
            .filter { it.sizeBytes > 0L }
            .groupBy { it.sizeBytes }
            .values
            .filter { it.size >= 2 }
        val groups = ArrayList<DuplicateGroup>()
        for (sizeGroup in sizeGroups) {
            if (fingerprints.isEmpty()) {
                // 旧调用方未提供内容指纹，保持按大小 / 分辨率 / 时长 / 类型的元数据兜底。
                sizeGroup.groupBy { signature(it) }.forEach { (sig, list) ->
                    if (list.size >= 2) groups += DuplicateGroup(sig, list)
                }
            } else {
                val hashed = sizeGroup.mapNotNull { item ->
                    fingerprints[item.id]?.sha256?.takeIf { it.isNotBlank() }?.let { it to item }
                }
                hashed.groupBy({ it.first }, { it.second }).forEach { (hash, list) ->
                    if (list.size >= 2) groups += DuplicateGroup("sha256:$hash", list)
                }
            }
        }
        return groups.sortedWith(
            compareByDescending<DuplicateGroup> { it.reclaimableBytes }.thenBy { it.signature },
        )
    }

    private fun similarGroups(
        sorted: List<MediaItem>,
        fingerprints: Map<Long, MediaFingerprint>,
        threshold: Int,
        excludedIds: Set<Long>,
    ): List<SimilarGroup> {
        if (fingerprints.isEmpty() || threshold < 0) return emptyList()
        val candidates = sorted.filter { item ->
            !item.isVideo && item.id !in excludedIds && item.sizeBytes > 0L &&
                fingerprints[item.id]?.perceptualHash != null
        }
        if (candidates.size < 2) return emptyList()
        val parent = IntArray(candidates.size) { it }
        fun find(x: Int): Int {
            var cur = x
            while (parent[cur] != cur) {
                parent[cur] = parent[parent[cur]]
                cur = parent[cur]
            }
            return cur
        }
        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[rb] = ra
        }
        val hashes = LongArray(candidates.size) { fingerprints.getValue(candidates[it].id).perceptualHash!! }
        for (i in candidates.indices) {
            for (j in i + 1 until candidates.size) {
                if (ImageSimilarity.hammingDistance(hashes[i], hashes[j]) <= threshold) union(i, j)
            }
        }
        val components = LinkedHashMap<Int, MutableList<MediaItem>>()
        for (i in candidates.indices) {
            components.getOrPut(find(i)) { ArrayList() }.add(candidates[i])
        }
        return components.values
            .filter { it.size >= 2 }
            .map { list ->
                val bestFirst = list.sortedWith(
                    compareByDescending<MediaItem> { it.pixelCount }
                        .thenByDescending { it.timelineSec }
                        .thenByDescending { it.sizeBytes }
                        .thenBy { it.id },
                )
                SimilarGroup(bestFirst)
            }
            .sortedWith(
                compareByDescending<SimilarGroup> { it.reclaimableBytes }
                    .thenBy { it.items.first().id },
            )
    }

    private fun signature(item: MediaItem): String {
        val durationBucket = if (item.isVideo) item.durationMs / 1000L else 0L
        return "${item.sizeBytes}:${item.width}x${item.height}:$durationBucket:${if (item.isVideo) "v" else "i"}"
    }
}
