package com.zenkit.gallery.domain

/** 时间线 / 筛选条件。 */
enum class MediaFilter {
    ALL,
    IMAGES,
    VIDEOS,
    FAVORITES,
    ;

    fun matches(item: MediaItem, favorites: Set<Long>): Boolean = when (this) {
        ALL -> true
        IMAGES -> !item.isVideo
        VIDEOS -> item.isVideo
        FAVORITES -> item.id in favorites
    }
}
