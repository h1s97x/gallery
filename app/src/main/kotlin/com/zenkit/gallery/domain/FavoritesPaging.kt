package com.zenkit.gallery.domain

/**
 * 「收藏」筛选的分页：把收藏 id 拼进 SQL `IN (?, ?, ...)` 会受 SQLite 绑定参数数量上限限制
 * （此前截断到 800 个），因此改为读取候选媒体后在内存中按收藏集合过滤，再按 offset / limit 切片。
 */
object FavoritesPaging {
    fun page(items: List<MediaItem>, favorites: Set<Long>, offset: Int, limit: Int): MediaPage {
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceAtLeast(1)
        if (favorites.isEmpty() || items.isEmpty()) {
            return MediaPage(items = emptyList(), nextOffset = safeOffset, hasMore = false)
        }
        val matched = items.filter { it.id in favorites }
        if (safeOffset >= matched.size) {
            return MediaPage(items = emptyList(), nextOffset = safeOffset, hasMore = false)
        }
        val end = (safeOffset + safeLimit).coerceAtMost(matched.size)
        return MediaPage(
            items = matched.subList(safeOffset, end).toList(),
            nextOffset = end,
            hasMore = end < matched.size,
        )
    }
}
