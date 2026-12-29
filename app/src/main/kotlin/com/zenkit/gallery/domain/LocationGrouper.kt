package com.zenkit.gallery.domain

import java.util.Locale

/** 经纬度坐标（来自 EXIF GPS）。 */
data class GeoPoint(val latitude: Double, val longitude: Double) {
    val isValid: Boolean
        get() = latitude in -90.0..90.0 && longitude in -180.0..180.0 && !(latitude == 0.0 && longitude == 0.0)
}

/** 按拍摄地点聚合出的地点图集（不做地图可视化）。 */
data class LocationAlbum(
    val key: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val itemCount: Int,
    val coverId: Long,
    val coverIsVideo: Boolean,
    val latestSec: Long,
    val items: List<MediaItem>,
)

/** 读取照片 EXIF 经纬度的抽象（真实实现读 ExifInterface，测试用内存实现）。 */
interface LocationProvider {
    suspend fun readLocations(items: List<MediaItem>): Map<Long, GeoPoint>
}

/**
 * 把带 GPS 的媒体按约 1 公里网格（保留两位小数）聚类为地点图集；
 * 不联网做逆地理编码，名称使用坐标文本（如「31.23°N, 121.47°E」）。
 */
object LocationGrouper {

    fun group(items: List<MediaItem>, locations: Map<Long, GeoPoint>): List<LocationAlbum> {
        if (items.isEmpty() || locations.isEmpty()) return emptyList()
        data class Bucket(val lat: Double, val lon: Double, val list: MutableList<MediaItem>)
        val buckets = LinkedHashMap<String, Bucket>()
        for (item in TimelineGrouper.sortNewestFirst(items)) {
            val point = locations[item.id] ?: continue
            if (!point.isValid) continue
            val lat = round2(point.latitude)
            val lon = round2(point.longitude)
            val key = String.format(Locale.ROOT, "%.2f,%.2f", lat, lon)
            buckets.getOrPut(key) { Bucket(lat, lon, ArrayList()) }.list.add(item)
        }
        return buckets.map { (key, bucket) ->
            val cover = bucket.list.first()
            LocationAlbum(
                key = key,
                name = formatCoordinates(bucket.lat, bucket.lon),
                latitude = bucket.lat,
                longitude = bucket.lon,
                itemCount = bucket.list.size,
                coverId = cover.id,
                coverIsVideo = cover.isVideo,
                latestSec = cover.timelineSec,
                items = bucket.list,
            )
        }.sortedWith(compareByDescending<LocationAlbum> { it.latestSec }.thenByDescending { it.itemCount }.thenBy { it.key })
    }

    fun formatCoordinates(latitude: Double, longitude: Double): String {
        val latDir = if (latitude >= 0) "N" else "S"
        val lonDir = if (longitude >= 0) "E" else "W"
        return String.format(
            Locale.ROOT,
            "%.2f°%s, %.2f°%s",
            kotlin.math.abs(latitude),
            latDir,
            kotlin.math.abs(longitude),
            lonDir,
        )
    }

    private fun round2(value: Double): Double = Math.round(value * 100.0) / 100.0
}
