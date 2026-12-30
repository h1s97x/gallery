package com.zenkit.gallery.data

import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.net.Uri
import com.zenkit.gallery.domain.ImageSimilarity
import com.zenkit.gallery.domain.MediaFingerprint
import com.zenkit.gallery.domain.MediaFingerprintProvider
import com.zenkit.gallery.domain.MediaItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * 本地媒体内容指纹读取器：
 * - 仅对同大小候选（>=2 个）计算 SHA-256，避免对全库文件无谓读取；
 * - 对图片解码缩小后计算 64 位 dHash 用于相似照片聚类；
 * - 结果按 id + 大小 + 修改时间缓存在内存，读取失败的文件直接跳过，不影响其他项。
 */
class MediaFingerprintScanner(
    private val resolver: ContentResolver,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : MediaFingerprintProvider {
    private val shaCache = ConcurrentHashMap<String, String>()
    private val hashCache = ConcurrentHashMap<String, Long>()

    override suspend fun fingerprints(items: List<MediaItem>): Map<Long, MediaFingerprint> =
        withContext(io) {
            val result = HashMap<Long, MediaFingerprint>(items.size)
            fun merge(item: MediaItem, transform: (MediaFingerprint) -> MediaFingerprint) {
                result[item.id] = transform(result[item.id] ?: MediaFingerprint())
            }
            val sameSize = items
                .filter { it.sizeBytes > 0L }
                .groupBy { it.sizeBytes }
                .values
                .filter { it.size >= 2 }
                .flatten()
            for (item in sameSize) {
                val sha = sha256(item)
                if (sha.isNotEmpty()) merge(item) { it.copy(sha256 = sha) }
            }
            for (item in items) {
                if (item.isVideo || item.sizeBytes <= 0L) continue
                val hash = perceptualHash(item) ?: continue
                merge(item) { it.copy(perceptualHash = hash) }
            }
            result
        }

    private fun cacheKey(item: MediaItem): String =
        "${item.id}:${item.sizeBytes}:${item.dateModifiedSec}"

    private fun sha256(item: MediaItem): String {
        val key = cacheKey(item)
        shaCache[key]?.let { return it }
        val digest = runCatching<String?> {
            resolver.openInputStream(Uri.parse(item.contentUri))?.use { input ->
                val md = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    md.update(buffer, 0, read)
                }
                md.digest().joinToString("") { byte -> "%02x".format(byte) }
            }
        }.getOrNull().orEmpty()
        if (digest.isNotEmpty()) shaCache[key] = digest
        return digest
    }

    private fun perceptualHash(item: MediaItem): Long? {
        val key = cacheKey(item)
        hashCache[key]?.let { return it }
        val hash = runCatching<Long?> {
            val uri = Uri.parse(item.contentUri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sample = 1
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxSide / sample > MAX_HASH_SIDE) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                ?: return@runCatching null
            try {
                val width = bitmap.width
                val height = bitmap.height
                if (width <= 0 || height <= 0) return@runCatching null
                val pixels = IntArray(width * height)
                bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
                ImageSimilarity.dHashFromArgb(pixels, width, height)
            } finally {
                bitmap.recycle()
            }
        }.getOrNull()
        if (hash != null) hashCache[key] = hash
        return hash
    }

    companion object {
        private const val MAX_HASH_SIDE = 96
    }
}
