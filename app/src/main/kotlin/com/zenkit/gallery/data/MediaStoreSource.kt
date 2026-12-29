package com.zenkit.gallery.data

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import com.zenkit.gallery.domain.FavoritesCodec
import com.zenkit.gallery.domain.FavoritesPaging
import com.zenkit.gallery.domain.MediaFilter
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.MediaPage
import com.zenkit.gallery.domain.MediaQuery
import com.zenkit.gallery.domain.MediaRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 基于 MediaStore.Files 的媒体数据源：一次查询同时覆盖图片与视频，
 * 按 date_added 倒序分页（API 30+ 走 Bundle 的 LIMIT/OFFSET，旧版走 sortOrder 追加 LIMIT）。
 */
class MediaStoreSource(
    private val resolver: ContentResolver,
    private val favoritesStore: FavoritesStore,
    private val sdkInt: Int = Build.VERSION.SDK_INT,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : MediaRepository {

    private val _favorites = MutableStateFlow(favoritesStore.load())
    override val favorites: StateFlow<Set<Long>> = _favorites.asStateFlow()

    private val collectionUri: Uri = MediaStore.Files.getContentUri(VOLUME_EXTERNAL)

    override fun toggleFavorite(id: Long) {
        if (id <= 0L) return
        updateFavorites(FavoritesCodec.toggle(_favorites.value, id))
    }

    override fun removeFavorites(ids: Set<Long>) {
        if (ids.isEmpty()) return
        val current = _favorites.value
        val next = current - ids
        if (next != current) updateFavorites(next)
    }

    private fun updateFavorites(next: Set<Long>) {
        _favorites.value = next
        favoritesStore.save(next)
    }

    override suspend fun loadPage(query: MediaQuery): MediaPage = withContext(io) {
        if (query.filter == MediaFilter.FAVORITES) {
            return@withContext loadFavoritePage(query)
        }
        val selection = buildSelection(query)
        val limit = query.limit.coerceIn(1, MAX_PAGE_SIZE)
        val cursor = runQuery(selection, limit = limit, offset = query.offset)
        cursor.use { c ->
            if (c == null) {
                return@withContext MediaPage(items = emptyList(), nextOffset = query.offset, hasMore = false)
            }
            val items = readItems(c)
            val consumed = c.count
            MediaPage(
                items = items,
                nextOffset = query.offset + consumed,
                hasMore = consumed >= limit,
            )
        }
    }

    /**
     * 「收藏」筛选：MediaStore 不支持按应用内收藏集合查询，这里读取候选媒体后交由
     * [FavoritesPaging] 在内存中过滤并按 offset / limit 分页，解除 SQLite 绑定参数数量上限。
     */
    private fun loadFavoritePage(query: MediaQuery): MediaPage {
        val favorites = _favorites.value
        if (favorites.isEmpty()) {
            return MediaPage(items = emptyList(), nextOffset = query.offset, hasMore = false)
        }
        val limit = query.limit.coerceIn(1, MAX_PAGE_SIZE)
        val items = runQuery(buildSelection(query), limit = null, offset = 0).use { c ->
            if (c == null) emptyList() else readItems(c)
        }
        return FavoritesPaging.page(items, favorites, query.offset, limit)
    }

    override suspend fun loadAllForAlbums(): List<MediaItem> = withContext(io) {
        val selection = Selection("(media_type=? OR media_type=?)", arrayOf(IMAGE_TYPE.toString(), VIDEO_TYPE.toString()))
        runQuery(selection, limit = null, offset = 0).use { c ->
            if (c == null) emptyList() else readItems(c)
        }
    }

    private fun runQuery(selection: Selection, limit: Int?, offset: Int): Cursor? {
        val projection = projection()
        val sort = "$SORT_ORDER"
        return if (sdkInt >= 30) {
            val args = Bundle().apply {
                putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection.clause)
                putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selection.args)
                putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, sort)
                if (limit != null) {
                    putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
                    putInt(ContentResolver.QUERY_ARG_OFFSET, offset)
                }
            }
            resolver.query(collectionUri, projection, args, null)
        } else {
            val sortOrder = if (limit != null) "$sort LIMIT $limit OFFSET $offset" else sort
            resolver.query(collectionUri, projection, selection.clause, selection.args, sortOrder)
        }
    }

    private fun buildSelection(query: MediaQuery): Selection {
        val clauses = ArrayList<String>()
        val args = ArrayList<String>()
        when (query.filter) {
            MediaFilter.ALL -> {
                clauses += "(media_type=? OR media_type=?)"
                args += IMAGE_TYPE.toString()
                args += VIDEO_TYPE.toString()
            }
            MediaFilter.IMAGES -> {
                clauses += "media_type=?"
                args += IMAGE_TYPE.toString()
            }
            MediaFilter.VIDEOS -> {
                clauses += "media_type=?"
                args += VIDEO_TYPE.toString()
            }
            MediaFilter.FAVORITES -> {
                // 收藏集合在内存中过滤（见 loadFavoritePage），SQL 只约束媒体类型
                clauses += "(media_type=? OR media_type=?)"
                args += IMAGE_TYPE.toString()
                args += VIDEO_TYPE.toString()
            }
        }
        if (query.bucketId != null) {
            clauses += "bucket_id=?"
            args += query.bucketId.toString()
        }
        return Selection(clauses.joinToString(" AND "), args.toTypedArray())
    }

    private fun projection(): Array<String> {
        val columns = ArrayList<String>(14)
        columns += MediaStore.MediaColumns._ID
        columns += MediaStore.MediaColumns.DISPLAY_NAME
        columns += MediaStore.MediaColumns.MIME_TYPE
        columns += MediaStore.MediaColumns.DATE_ADDED
        columns += MediaStore.MediaColumns.DATE_MODIFIED
        columns += MediaStore.MediaColumns.DATE_TAKEN
        columns += MediaStore.MediaColumns.SIZE
        columns += MediaStore.MediaColumns.WIDTH
        columns += MediaStore.MediaColumns.HEIGHT
        columns += MediaStore.Files.FileColumns.MEDIA_TYPE
        columns += MediaStore.Video.VideoColumns.DURATION
        columns += MediaStore.Images.ImageColumns.BUCKET_ID
        columns += MediaStore.Images.ImageColumns.BUCKET_DISPLAY_NAME
        if (sdkInt >= 29) {
            columns += MediaStore.MediaColumns.RELATIVE_PATH
        } else {
            @Suppress("DEPRECATION")
            columns += MediaStore.MediaColumns.DATA
        }
        if (sdkInt >= 30) {
            columns += MediaStore.MediaColumns.XMP
        }
        return columns.toTypedArray()
    }

    private fun readItems(cursor: Cursor): List<MediaItem> {
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
        val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
        val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
        val dateAddedCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
        val dateModifiedCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
        val dateTakenCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
        val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
        val widthCol = cursor.getColumnIndex(MediaStore.MediaColumns.WIDTH)
        val heightCol = cursor.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
        val mediaTypeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.MEDIA_TYPE)
        val durationCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.DURATION)
        val bucketIdCol = cursor.getColumnIndex(MediaStore.Images.ImageColumns.BUCKET_ID)
        val bucketNameCol = cursor.getColumnIndex(MediaStore.Images.ImageColumns.BUCKET_DISPLAY_NAME)
        val pathCol = cursor.getColumnIndex(if (sdkInt >= 29) MediaStore.MediaColumns.RELATIVE_PATH else "_data")
        val xmpCol = if (sdkInt >= 30) cursor.getColumnIndex("xmp") else -1

        val items = ArrayList<MediaItem>(cursor.count)
        while (cursor.moveToNext()) {
            val mediaType = cursor.intAt(mediaTypeCol, 0)
            val isVideo = mediaType == VIDEO_TYPE
            if (!isVideo && mediaType != IMAGE_TYPE) continue
            val id = cursor.longAt(idCol, -1L)
            if (id <= 0L) continue
            val rawPath = cursor.stringAt(pathCol, "")
            val relativePath = if (sdkInt >= 29) rawPath else legacyRelativePath(rawPath)
            items += MediaItem(
                id = id,
                isVideo = isVideo,
                displayName = cursor.stringAt(nameCol, ""),
                mimeType = cursor.stringAt(mimeCol, "").ifBlank { if (isVideo) "video/*" else "image/*" },
                dateAddedSec = cursor.longAt(dateAddedCol, 0L),
                dateModifiedSec = cursor.longAt(dateModifiedCol, 0L),
                sizeBytes = cursor.longAt(sizeCol, 0L),
                width = cursor.intAt(widthCol, 0),
                height = cursor.intAt(heightCol, 0),
                durationMs = if (isVideo) cursor.longAt(durationCol, 0L) else 0L,
                bucketId = cursor.longAt(bucketIdCol, 0L),
                bucketName = cursor.stringAt(bucketNameCol, ""),
                relativePath = relativePath,
                dateTakenMs = cursor.longAt(dateTakenCol, 0L),
                isMotionPhoto = if (isVideo) false else looksLikeMotionPhoto(cursor.stringAt(xmpCol, "")),
            )
        }
        return items
    }

    /** Motion Photo / 实况照片在 XMP 中带有 GCamera:MicroVideo 或 MotionPhoto 标记。 */
    private fun looksLikeMotionPhoto(xmp: String): Boolean {
        if (xmp.isBlank()) return false
        return xmp.contains("MotionPhoto", ignoreCase = true) ||
            xmp.contains("MicroVideo", ignoreCase = true) ||
            xmp.contains("GCamera", ignoreCase = true)
    }

    private fun legacyRelativePath(filePath: String): String {
        if (filePath.isBlank()) return ""
        val parent = File(filePath).parent ?: return ""
        return parent.removePrefix("/storage/emulated/0/")
            .removePrefix("/sdcard/")
            .trim('/')
    }

    private data class Selection(val clause: String, val args: Array<String>)

    private companion object {
        const val VOLUME_EXTERNAL = "external"
        const val SORT_ORDER = "date_added DESC, _id DESC"
        const val IMAGE_TYPE = 1
        const val VIDEO_TYPE = 3
        const val MAX_PAGE_SIZE = 200
    }
}

private fun Cursor.stringAt(index: Int, fallback: String): String =
    if (index >= 0 && !isNull(index)) getString(index) ?: fallback else fallback

private fun Cursor.longAt(index: Int, fallback: Long): Long =
    if (index >= 0 && !isNull(index)) getLong(index) else fallback

private fun Cursor.intAt(index: Int, fallback: Int): Int =
    if (index >= 0 && !isNull(index)) getInt(index) else fallback
