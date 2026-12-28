package com.zenkit.gallery.domain

/** 相册（按 MediaStore bucket 聚合）。 */
data class Album(
    val bucketId: Long,
    val name: String,
    val rawName: String,
    val itemCount: Int,
    val coverId: Long,
    val coverIsVideo: Boolean,
    val latestDateSec: Long,
)

/** 按 bucket 聚合相册，按最近更新倒序排列，封面取最新一项。 */
object AlbumGrouper {
    fun group(items: List<MediaItem>): List<Album> {
        if (items.isEmpty()) return emptyList()
        val buckets = HashMap<Long, MutableList<MediaItem>>()
        for (item in items) {
            buckets.getOrPut(item.bucketId) { ArrayList() }.add(item)
        }
        return buckets.map { (bucketId, list) ->
            val latest = list.maxWithOrNull(
                compareBy<MediaItem> { it.dateAddedSec }.thenBy { it.id },
            ) ?: return@map null
            val rawName = list.firstOrNull { it.bucketName.isNotBlank() }?.bucketName?.trim().orEmpty()
            Album(
                bucketId = bucketId,
                name = BucketLabels.displayName(rawName),
                rawName = rawName,
                itemCount = list.size,
                coverId = latest.id,
                coverIsVideo = latest.isVideo,
                latestDateSec = latest.dateAddedSec,
            )
        }.filterNotNull().sortedWith(
            compareByDescending<Album> { it.latestDateSec }
                .thenByDescending { it.itemCount }
                .thenBy { it.bucketId },
        )
    }
}
