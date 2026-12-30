package com.zenkit.gallery.domain

/** 本地偏好读写抽象（真实实现为 SharedPreferences，测试用内存实现）。 */
interface GalleryPreferences {
    fun loadColumns(): Int
    fun saveColumns(columns: Int)
    fun loadAlbumSort(): AlbumSort
    fun saveAlbumSort(sort: AlbumSort)
    fun loadPinnedOrder(): List<PinnedAlbum>
    fun savePinnedOrder(order: List<PinnedAlbum>)
    fun loadCustomAlbums(): List<String> = emptyList()
    fun saveCustomAlbums(albums: List<String>) = Unit
}
