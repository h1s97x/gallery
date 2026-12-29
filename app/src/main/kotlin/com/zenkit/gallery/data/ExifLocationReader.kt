package com.zenkit.gallery.data

import android.content.ContentResolver
import android.media.ExifInterface
import android.net.Uri
import com.zenkit.gallery.domain.GeoPoint
import com.zenkit.gallery.domain.LocationProvider
import com.zenkit.gallery.domain.MediaItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 通过系统自带的 android.media.ExifInterface 读取照片 EXIF 中的 GPS 经纬度。
 * 不联网、不引入第三方库；视频、无 GPS 或读取失败的文件直接跳过。
 */
class ExifLocationReader(
    private val resolver: ContentResolver,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : LocationProvider {

    override suspend fun readLocations(items: List<MediaItem>): Map<Long, GeoPoint> = withContext(io) {
        val result = LinkedHashMap<Long, GeoPoint>()
        for (item in items) {
            if (item.isVideo) continue
            val point = runCatching {
                val latLong = FloatArray(2)
                val has = resolver.openInputStream(Uri.parse(item.contentUri))?.use { stream ->
                    ExifInterface(stream).getLatLong(latLong)
                } ?: false
                if (has) GeoPoint(latLong[0].toDouble(), latLong[1].toDouble()) else null
            }.getOrNull()
            if (point != null && point.isValid) result[item.id] = point
        }
        result
    }
}
