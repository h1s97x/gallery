package com.zenkit.gallery.domain

import java.text.Collator
import java.util.Locale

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

/** 按 bucket 聚合相册，封面取最新一项，默认按最近更新倒序。 */
object AlbumGrouper {
    fun group(items: List<MediaItem>, sort: AlbumSort = AlbumSort.DEFAULT): List<Album> {
        if (items.isEmpty()) return emptyList()
        val buckets = HashMap<Long, MutableList<MediaItem>>()
        for (item in items) {
            buckets.getOrPut(item.bucketId) { ArrayList() }.add(item)
        }
        val albums = buckets.map { (bucketId, list) ->
            val latest = list.maxWithOrNull(
                compareBy<MediaItem> { it.timelineSec }.thenBy { it.id },
            ) ?: return@map null
            val rawName = list.firstOrNull { it.bucketName.isNotBlank() }?.bucketName?.trim().orEmpty()
            Album(
                bucketId = bucketId,
                name = BucketLabels.displayName(rawName),
                rawName = rawName,
                itemCount = list.size,
                coverId = latest.id,
                coverIsVideo = latest.isVideo,
                latestDateSec = latest.timelineSec,
            )
        }.filterNotNull()
        return sort(albums, sort)
    }

    /** 对已聚合的相册列表按 [sort] 排序（切换排序方式时无需重新扫描媒体）。 */
    fun sort(albums: List<Album>, sort: AlbumSort): List<Album> = when (sort) {
        AlbumSort.RECENT -> albums.sortedWith(
            compareByDescending<Album> { it.latestDateSec }
                .thenByDescending { it.itemCount }
                .thenBy { it.bucketId },
        )
        AlbumSort.COUNT -> albums.sortedWith(
            compareByDescending<Album> { it.itemCount }
                .thenByDescending { it.latestDateSec }
                .thenBy { it.bucketId },
        )
        AlbumSort.NAME -> {
            val collator = Collator.getInstance(Locale.CHINA)
            albums.sortedWith { a, b ->
                val byName = collator.compare(a.name, b.name)
                if (byName != 0) byName else a.bucketId.compareTo(b.bucketId)
            }
        }
    }
}
