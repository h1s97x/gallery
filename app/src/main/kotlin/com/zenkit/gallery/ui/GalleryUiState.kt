package com.zenkit.gallery.ui

import com.zenkit.gallery.domain.Album
import com.zenkit.gallery.domain.AlbumSort
import com.zenkit.gallery.domain.GridColumns
import com.zenkit.gallery.domain.MediaFilter
import com.zenkit.gallery.domain.PagedItems
import com.zenkit.gallery.domain.SelectionState

/** 底部导航页签。 */
enum class GalleryTab { PHOTOS, ALBUMS }

/** 全屏查看器来自哪个列表（决定左右滑动与删除后刷新哪份数据）。 */
enum class ViewerOrigin { PHOTOS, ALBUM }

/** 已打开的相册详情。 */
data class AlbumRoute(val bucketId: Long, val name: String)

/** 全屏查看器当前聚焦的媒体。 */
data class ViewerRoute(val origin: ViewerOrigin, val itemId: Long)

/** 单页应用的完整界面状态。 */
data class GalleryUiState(
    val tab: GalleryTab = GalleryTab.PHOTOS,
    val filter: MediaFilter = MediaFilter.ALL,
    val photos: PagedItems = PagedItems(),
    val photosLoading: Boolean = false,
    val totalCount: Int = -1,
    val albums: List<Album> = emptyList(),
    val albumsLoaded: Boolean = false,
    val albumSort: AlbumSort = AlbumSort.DEFAULT,
    val albumOpen: AlbumRoute? = null,
    val albumItems: PagedItems = PagedItems(),
    val albumLoading: Boolean = false,
    val favorites: Set<Long> = emptySet(),
    val columns: GridColumns = GridColumns.DEFAULT,
    val selection: SelectionState = SelectionState(),
    val viewer: ViewerRoute? = null,
    val error: String? = null,
) {
    /** 当前处于多选界面的列表项（相册详情优先）。 */
    val selectableItems: List<com.zenkit.gallery.domain.MediaItem>
        get() = if (albumOpen != null) albumItems.items else photos.items

    /** 当前界面正在浏览的列表（查看器滑动来源）。 */
    fun viewerItems(origin: ViewerOrigin): List<com.zenkit.gallery.domain.MediaItem> =
        if (origin == ViewerOrigin.PHOTOS) photos.items else albumItems.items
}
