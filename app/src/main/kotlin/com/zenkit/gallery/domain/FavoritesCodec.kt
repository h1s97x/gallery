package com.zenkit.gallery.domain

/** 收藏记录的本地编解码：升序、逗号分隔的 ID 列表；损坏数据按可解析部分降级恢复。 */
object FavoritesCodec {
    fun encode(ids: Set<Long>): String = ids.filter { it > 0L }.sorted().joinToString(",")

    fun decode(raw: String?): Set<Long> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(',')
            .asSequence()
            .map { it.trim() }
            .mapNotNull { it.toLongOrNull() }
            .filter { it > 0L }
            .toSet()
    }

    fun toggle(ids: Set<Long>, id: Long): Set<Long> =
        if (id in ids) ids - id else ids + id
}
