package com.zenkit.gallery.data

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.ThumbnailPolicy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 应用内图片加载器（不引入第三方图片库）：
 * - 缩略图：API 29+ 用 ContentResolver.loadThumbnail（图片 / 视频帧通用）；旧版视频用 MediaStore 缩略图，图片按采样解码
 * - 原图：API 28+ 用 ImageDecoder（自动处理 EXIF 方向），旧版 BitmapFactory 采样 + EXIF 旋转
 * - 两级 LruCache（按 byteCount 计费），容量取堆上限的 1/8（缩略图）与 1/10（原图）
 */
class MediaImageLoader(
    context: Context,
    private val sdkInt: Int = Build.VERSION.SDK_INT,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val resolver: ContentResolver = context.applicationContext.contentResolver

    private val thumbCache = object : LruCache<String, Bitmap>(budgetBytes(8)) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private val fullCache = object : LruCache<String, Bitmap>(budgetBytes(10)) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private fun budgetBytes(divisor: Int): Int {
        val heapKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val budgetKb = (heapKb / divisor).coerceAtLeast(4 * 1024)
        return budgetKb * 1024
    }

    private fun thumbKey(id: Long, isVideo: Boolean): String =
        "t:${if (isVideo) 'v' else 'i'}:$id"

    private fun fullKey(id: Long, isVideo: Boolean): String =
        "f:${if (isVideo) 'v' else 'i'}:$id"

    fun peekThumb(id: Long, isVideo: Boolean): Bitmap? = thumbCache.get(thumbKey(id, isVideo))

    fun peekFull(id: Long, isVideo: Boolean): Bitmap? = fullCache.get(fullKey(id, isVideo))

    fun evict(ids: Set<Long>) {
        for (id in ids) {
            thumbCache.remove(thumbKey(id, false))
            thumbCache.remove(thumbKey(id, true))
            fullCache.remove(fullKey(id, false))
            fullCache.remove(fullKey(id, true))
        }
    }

    suspend fun loadThumb(
        id: Long,
        isVideo: Boolean,
        sizePx: Int = ThumbnailPolicy.THUMB_PX,
    ): Bitmap? {
        val key = thumbKey(id, isVideo)
        thumbCache.get(key)?.let { return it }
        return withContext(io) {
            thumbCache.get(key)?.let { return@withContext it }
            val bitmap = runCatching { decodeThumb(id, isVideo, sizePx) }.getOrNull()
            if (bitmap != null && !bitmap.isRecycled) thumbCache.put(key, bitmap)
            bitmap
        }
    }

    suspend fun loadFull(item: MediaItem, reqW: Int, reqH: Int): Bitmap? {
        val key = fullKey(item.id, item.isVideo)
        fullCache.get(key)?.let { return it }
        return withContext(io) {
            fullCache.get(key)?.let { return@withContext it }
            val bitmap = runCatching { decodeFull(item, reqW, reqH) }.getOrNull()
            if (bitmap != null && !bitmap.isRecycled) fullCache.put(key, bitmap)
            bitmap
        }
    }

    private fun mediaUri(id: Long, isVideo: Boolean): Uri =
        if (isVideo) {
            Uri.parse("content://media/external/video/media/$id")
        } else {
            Uri.parse("content://media/external/images/media/$id")
        }

    private fun decodeThumb(id: Long, isVideo: Boolean, sizePx: Int): Bitmap? {
        val uri = mediaUri(id, isVideo)
        return if (sdkInt >= Build.VERSION_CODES.Q) {
            resolver.loadThumbnail(uri, Size(sizePx, sizePx), null)
        } else if (isVideo) {
            @Suppress("DEPRECATION")
            MediaStore.Video.Thumbnails.getThumbnail(
                resolver,
                id,
                MediaStore.Video.Thumbnails.MINI_KIND,
                null,
            )
        } else {
            decodeSampled(uri, sizePx, sizePx)
        }
    }

    private fun decodeSampled(uri: Uri, reqW: Int, reqH: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null
        val sample = ThumbnailPolicy.computeInSampleSize(bounds.outWidth, bounds.outHeight, reqW, reqH)
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }
    }

    private fun decodeFull(item: MediaItem, reqW: Int, reqH: Int): Bitmap? {
        val uri = mediaUri(item.id, item.isVideo)
        if (item.isVideo) {
            return if (sdkInt >= Build.VERSION_CODES.Q) {
                resolver.loadThumbnail(uri, Size(reqW.coerceAtLeast(1), reqH.coerceAtLeast(1)), null)
            } else {
                null
            }
        }
        if (sdkInt >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(resolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val sample = ThumbnailPolicy.computeInSampleSize(
                    info.size.width,
                    info.size.height,
                    reqW,
                    reqH,
                )
                if (sample > 1) decoder.setTargetSampleSize(sample)
            }
        }
        // API 26 / 27：手动采样 + EXIF 方向纠正
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null
        val sample = ThumbnailPolicy.computeInSampleSize(bounds.outWidth, bounds.outHeight, reqW, reqH)
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        } ?: return null
        val orientation = resolver.openInputStream(uri)?.use { stream ->
            runCatching {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        return applyOrientation(raw, orientation)
    }

    private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }
}
