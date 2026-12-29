package com.zenkit.gallery.domain

/** 图集页顶部六张置顶卡片。 */
enum class PinnedAlbum(val key: String, val label: String) {
    RECENT("recent", "最近项目"),
    CAMERA("camera", "相机"),
    VIDEOS("videos", "视频"),
    SCREENSHOTS("screenshots", "截屏录屏"),
    FAVORITES("favorites", "个人收藏"),
    LIVE("live", "实况照片"),
    ;

    /** 该置顶卡片对应的媒体列表（按时间倒序）。 */
    fun items(all: List<MediaItem>, favorites: Set<Long>): List<MediaItem> {
        val selected = when (this) {
            RECENT -> all
            CAMERA -> all.filter { MediaClassifier.isCamera(it) }
            VIDEOS -> all.filter { it.isVideo }
            SCREENSHOTS -> all.filter { MediaClassifier.isScreenshotOrRecording(it) }
            FAVORITES -> all.filter { it.id in favorites }
            LIVE -> all.filter { MediaClassifier.isLivePhoto(it) }
        }
        return TimelineGrouper.sortNewestFirst(selected)
    }

    companion object {
        val DEFAULT_ORDER: List<PinnedAlbum> = entries.toList()

        /** 解析持久化顺序：兼容旧顺序、忽略未知项、补齐缺失项。 */
        fun fromOrder(keys: List<String>?): List<PinnedAlbum> {
            if (keys.isNullOrEmpty()) return DEFAULT_ORDER
            val known = keys.mapNotNull { key -> entries.firstOrNull { it.key == key } }.distinct()
            return known + DEFAULT_ORDER.filterNot { it in known }
        }

        fun parseKeys(value: String?): List<String> =
            value?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()

        fun toKeys(order: List<PinnedAlbum>): String = order.joinToString(",") { it.key }

        /** 上移 / 下移一张卡片，越界时原样返回。 */
        fun move(order: List<PinnedAlbum>, index: Int, delta: Int): List<PinnedAlbum> {
            val target = index + delta
            if (index !in order.indices || target !in order.indices) return order
            val next = order.toMutableList()
            val item = next.removeAt(index)
            next.add(target, item)
            return next
        }
    }
}
