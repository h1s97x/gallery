package com.zenkit.gallery.data

import android.content.Context
import com.zenkit.gallery.domain.AlbumEditPolicy
import com.zenkit.gallery.domain.AlbumSort
import com.zenkit.gallery.domain.GalleryPreferences
import com.zenkit.gallery.domain.GridColumns
import com.zenkit.gallery.domain.PinnedAlbum

/** 本地偏好：网格列数（3 / 4 / 5）、相册排序方式与置顶卡片顺序。 */
class SettingsStore(context: Context) : GalleryPreferences {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun loadColumns(): Int =
        GridColumns.fromColumns(prefs.getInt(KEY_COLUMNS, GridColumns.DEFAULT.columns)).columns

    override fun saveColumns(columns: Int) {
        prefs.edit().putInt(KEY_COLUMNS, GridColumns.fromColumns(columns).columns).apply()
    }

    override fun loadAlbumSort(): AlbumSort =
        AlbumSort.fromName(prefs.getString(KEY_ALBUM_SORT, null))

    override fun saveAlbumSort(sort: AlbumSort) {
        prefs.edit().putString(KEY_ALBUM_SORT, sort.name).apply()
    }

    override fun loadPinnedOrder(): List<PinnedAlbum> =
        PinnedAlbum.fromOrder(PinnedAlbum.parseKeys(prefs.getString(KEY_PINNED_ORDER, null)))

    override fun savePinnedOrder(order: List<PinnedAlbum>) {
        prefs.edit().putString(KEY_PINNED_ORDER, PinnedAlbum.toKeys(order)).apply()
    }

    override fun loadCustomAlbums(): List<String> =
        AlbumEditPolicy.parseCustomAlbums(prefs.getString(KEY_CUSTOM_ALBUMS, null))

    override fun saveCustomAlbums(albums: List<String>) {
        prefs.edit().putString(KEY_CUSTOM_ALBUMS, AlbumEditPolicy.encodeCustomAlbums(albums)).apply()
    }

    companion object {
        const val PREFS_NAME = "gallery_settings"
        const val KEY_COLUMNS = "grid_columns"
        const val KEY_ALBUM_SORT = "album_sort"
        const val KEY_PINNED_ORDER = "pinned_albums"
        const val KEY_CUSTOM_ALBUMS = "custom_albums"
    }
}
