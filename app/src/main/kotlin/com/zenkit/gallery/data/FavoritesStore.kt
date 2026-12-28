package com.zenkit.gallery.data

import android.content.Context
import com.zenkit.gallery.domain.FavoritesCodec

/** 收藏记录持久化（SharedPreferences 单键，纯 Kotlin 编解码）。 */
class FavoritesStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): Set<Long> = FavoritesCodec.decode(prefs.getString(KEY_FAVORITES, null))

    fun save(ids: Set<Long>) {
        prefs.edit().putString(KEY_FAVORITES, FavoritesCodec.encode(ids)).apply()
    }

    companion object {
        const val PREFS_NAME = "gallery_favorites"
        const val KEY_FAVORITES = "favorite_ids"
    }
}
