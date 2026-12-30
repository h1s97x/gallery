package com.zenkit.gallery.domain

/** 单个媒体的内容指纹：SHA-256 用于判定完全相同文件，dHash 用于相似照片聚类。 */
data class MediaFingerprint(
    val sha256: String = "",
    val perceptualHash: Long? = null,
)

/** 计算媒体内容指纹的抽象；真实实现切到 IO 线程按需读取文件，测试可注入假实现。 */
interface MediaFingerprintProvider {
    suspend fun fingerprints(items: List<MediaItem>): Map<Long, MediaFingerprint>
}

/**
 * 纯 Kotlin 的图片感知哈希：把 ARGB 像素按区域平均灰度缩到 9×8，
 * 比较每行相邻两格得到 64 位 dHash；汉明距离越小越相似。
 */
object ImageSimilarity {
    const val DEFAULT_THRESHOLD = 10

    fun dHashFromArgb(pixels: IntArray, width: Int, height: Int): Long? {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return null
        val grid = Array(8) { IntArray(9) }
        for (gy in 0 until 8) {
            val yStart = gy * height / 8
            val yEnd = maxOf(yStart + 1, (gy + 1) * height / 8).coerceAtMost(height)
            for (gx in 0 until 9) {
                val xStart = gx * width / 9
                val xEnd = maxOf(xStart + 1, (gx + 1) * width / 9).coerceAtMost(width)
                var sum = 0L
                var count = 0
                for (y in yStart until yEnd) {
                    val row = y * width
                    for (x in xStart until xEnd) {
                        val color = pixels[row + x]
                        val r = (color shr 16) and 0xFF
                        val g = (color shr 8) and 0xFF
                        val b = color and 0xFF
                        sum += (r * 299 + g * 587 + b * 114) / 1000
                        count++
                    }
                }
                grid[gy][gx] = if (count > 0) (sum / count).toInt() else 0
            }
        }
        var hash = 0L
        var bit = 0
        for (gy in 0 until 8) {
            for (gx in 0 until 8) {
                if (grid[gy][gx] > grid[gy][gx + 1]) hash = hash or (1L shl bit)
                bit++
            }
        }
        return hash
    }

    fun hammingDistance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    fun isSimilar(a: Long, b: Long, threshold: Int = DEFAULT_THRESHOLD): Boolean =
        hammingDistance(a, b) <= threshold
}
