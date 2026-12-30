package com.zenkit.gallery.domain

import kotlinx.coroutines.flow.StateFlow

/** 一页媒体查询结果。 */
data class MediaPage(
    val items: List<MediaItem>,
    val nextOffset: Int,
    val hasMore: Boolean,
)

/**
 * 已加载的分页累积状态。append 时按 id 去重；删除后把 nextOffset 回退，避免翻页漏项。
 */
data class PagedItems(
    val items: List<MediaItem> = emptyList(),
    val nextOffset: Int = 0,
    val hasMore: Boolean = true,
    val loaded: Boolean = false,
) {
    val isEmpty: Boolean get() = items.isEmpty()
    val canLoadMore: Boolean get() = hasMore

    fun append(page: MediaPage): PagedItems {
        val known = HashSet<Long>(items.size * 2 + 16)
        for (item in items) known.add(item.id)
        val merged = ArrayList<MediaItem>(items.size + page.items.size)
        merged.addAll(items)
        for (item in page.items) {
            if (known.add(item.id)) merged.add(item)
        }
        return PagedItems(
            items = merged,
            nextOffset = page.nextOffset,
            hasMore = page.hasMore && page.items.isNotEmpty(),
            loaded = true,
        )
    }

    /** 从已加载列表里移除（系统删除成功后调用）。 */
    fun removeIds(ids: Set<Long>): PagedItems {
        if (ids.isEmpty() || items.isEmpty()) return this
        val kept = items.filterNot { it.id in ids }
        val removed = items.size - kept.size
        if (removed == 0) return this
        return copy(items = kept, nextOffset = (nextOffset - removed).coerceAtLeast(0))
    }
}

/** 媒体查询参数。 */
data class MediaQuery(
    val filter: MediaFilter = MediaFilter.ALL,
    val bucketId: Long? = null,
    val offset: Int = 0,
    val limit: Int = DEFAULT_PAGE_SIZE,
) {
    companion object {
        const val DEFAULT_PAGE_SIZE = 60
    }
}

/** 相册写入（重命名 / 移动）结果：需要用户授权时返回待授权的媒体 URI。 */
sealed interface AlbumWriteResult {
    data class Success(val updated: Int) : AlbumWriteResult
    data class RequiresConsent(val uris: List<String>) : AlbumWriteResult
    data class Unsupported(val message: String) : AlbumWriteResult
    data class Failed(val message: String) : AlbumWriteResult
}

/** 媒体数据来源抽象（真实实现基于 MediaStore，测试用内存假实现）。 */
interface MediaRepository {
    val favorites: StateFlow<Set<Long>>

    suspend fun loadPage(query: MediaQuery): MediaPage

    /** 一次性读取全部图片 + 视频（仅用于相册聚合与总数统计）。 */
    suspend fun loadAllForAlbums(): List<MediaItem>

    fun toggleFavorite(id: Long)

    fun removeFavorites(ids: Set<Long>)

    /** 重命名相册：把该相册下所有媒体移动到同一顶层目录下的新相册目录。 */
    suspend fun renameAlbum(
        items: List<MediaItem>,
        newName: String,
        consentGranted: Boolean = false,
    ): AlbumWriteResult = AlbumWriteResult.Unsupported(MSG_ALBUM_WRITE_UNSUPPORTED)

    /** 把媒体移动到指定相册（不存在时会随写入自动创建目录）。 */
    suspend fun moveToAlbum(
        items: List<MediaItem>,
        albumName: String,
        consentGranted: Boolean = false,
    ): AlbumWriteResult = AlbumWriteResult.Unsupported(MSG_ALBUM_WRITE_UNSUPPORTED)

    companion object {
        const val MSG_ALBUM_WRITE_UNSUPPORTED = "当前系统版本不支持应用内修改相册，请前往系统相册或文件管理操作"
    }
}
