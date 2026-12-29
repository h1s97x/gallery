package com.zenkit.gallery.data

import android.content.Context
import com.zenkit.gallery.domain.AlbumSort
import com.zenkit.gallery.domain.GalleryPreferences
import com.zenkit.gallery.domain.GridColumns

/** 本地偏好：网格列数（3 / 4 / 5）与相册排序方式。 */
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

    companion object {
        const val PREFS_NAME = "gallery_settings"
        const val KEY_COLUMNS = "grid_columns"
        const val KEY_ALBUM_SORT = "album_sort"
    }
}
