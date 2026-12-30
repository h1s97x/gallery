package com.zenkit.gallery.ui

import com.zenkit.gallery.domain.Album
import com.zenkit.gallery.domain.AlbumSort
import com.zenkit.gallery.domain.CleanupSuggestions
import com.zenkit.gallery.domain.CleanupTab
import com.zenkit.gallery.domain.GridColumns
import com.zenkit.gallery.domain.LocationAlbum
import com.zenkit.gallery.domain.MediaFilter
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.PagedItems
import com.zenkit.gallery.domain.PinnedAlbum
import com.zenkit.gallery.domain.PrivateEntry
import com.zenkit.gallery.domain.SelectionState
import com.zenkit.gallery.domain.TimelineScale
import com.zenkit.gallery.domain.TrashEntry

/** 底部导航页签。 */
enum class GalleryTab { PHOTOS, ALBUMS }

/** 全屏查看器来自哪个列表（决定左右滑动与删除后刷新哪份数据）。 */
enum class ViewerOrigin { PHOTOS, ALBUM }

/** 图集页「更多项目」下的二级页面。 */
enum class ExtraScreen { TRASH, CLEANUP, PRIVATE, LOCATIONS }

/** 已打开的相册详情；virtual = true 时使用预置的 albumItems（置顶 / 类型 / 地点等虚拟图集），不分页。 */
data class AlbumRoute(
    val bucketId: Long,
    val name: String,
    val virtual: Boolean = false,
) {
    companion object {
        const val VIRTUAL_BUCKET_ID = -1L
    }
}

/** 全屏查看器当前聚焦的媒体。 */
data class ViewerRoute(val origin: ViewerOrigin, val itemId: Long)

/** 系统写入授权弹窗的待确认请求（相册重命名 / 移动）。 */
data class WriteConsent(val uris: List<String>, val title: String)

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
    /** 一次性操作结果提示（Snackbar），消费后清空。 */
    val message: String? = null,
    // ---- 本轮改版新增状态 ----
    val timelineScale: TimelineScale = TimelineScale.DEFAULT,
    val immersive: Boolean = false,
    val showDateHeaders: Boolean = true,
    /** 全量媒体（用于月 / 年视图、置顶卡片计数、清理建议与地点分组）。 */
    val allItems: List<MediaItem> = emptyList(),
    val pinnedOrder: List<PinnedAlbum> = PinnedAlbum.DEFAULT_ORDER,
    val extraScreen: ExtraScreen? = null,
    val trash: List<TrashEntry> = emptyList(),
    /** 最近删除多选中的条目 id。 */
    val trashSelectedIds: Set<String> = emptySet(),
    val trashLoaded: Boolean = false,
    val trashLoading: Boolean = false,
    val cleanup: CleanupSuggestions = CleanupSuggestions(),
    val cleanupLoaded: Boolean = false,
    val cleanupLoading: Boolean = false,
    val cleanupTab: CleanupTab = CleanupTab.BIG_FILES,
    val locationAlbums: List<LocationAlbum> = emptyList(),
    val locationsLoaded: Boolean = false,
    val locationsLoading: Boolean = false,
    val privateEntries: List<PrivateEntry> = emptyList(),
    val privateLoaded: Boolean = false,
    val privateLoading: Boolean = false,
    val privatePicking: Boolean = false,
    /** 私密图集正常模式下多选中的条目 id。 */
    val privateSelectedIds: Set<String> = emptySet(),
    /** 已移入私密图集的原始媒体 id，在应用内从时间线与各图集中隐藏。 */
    val privateSourceIds: Set<Long> = emptySet(),
    /** 私密图集是否已设置数字密码。 */
    val vaultConfigured: Boolean = true,
    /** 私密图集是否处于锁定状态（进入、退后台、手动锁定后为 true）。 */
    val vaultLocked: Boolean = false,
    val vaultFailedAttempts: Int = 0,
    val vaultLockoutUntilSec: Long = 0L,
    /** 是否在「更多项目」中隐藏私密图集入口（仍可长按「更多项目」进入）。 */
    val vaultHiddenEntry: Boolean = false,
    /** 新建的空相册（应用内占位，移入媒体后在系统相册中成为真实目录）。 */
    val customAlbums: List<String> = emptyList(),
    /** 等待界面层弹出系统写入授权弹窗的操作。 */
    val pendingWriteConsent: WriteConsent? = null,
    /** 时间线本地搜索关键字（文件名 / 相册 / 日期 / 类型）。 */
    val searchQuery: String = "",
) {
    /** 过滤掉已加入私密图集后隐藏的条目。 */
    val visibleAllItems: List<MediaItem>
        get() = if (privateSourceIds.isEmpty()) allItems else allItems.filterNot { it.id in privateSourceIds }

    val visiblePhotos: List<MediaItem>
        get() = if (privateSourceIds.isEmpty()) photos.items else photos.items.filterNot { it.id in privateSourceIds }

    val visibleAlbumItems: List<MediaItem>
        get() = if (privateSourceIds.isEmpty()) albumItems.items else albumItems.items.filterNot { it.id in privateSourceIds }

    /** 当前处于多选界面的列表项（相册详情优先）。 */
    val selectableItems: List<MediaItem>
        get() = if (albumOpen != null) visibleAlbumItems else visiblePhotos

    /** 当前界面正在浏览的列表（查看器滑动来源）。 */
    fun viewerItems(origin: ViewerOrigin): List<MediaItem> =
        if (origin == ViewerOrigin.PHOTOS) visiblePhotos else visibleAlbumItems
}
