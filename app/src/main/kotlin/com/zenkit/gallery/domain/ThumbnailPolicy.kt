package com.zenkit.gallery.domain

/** 图片解码采样计算：取不超过 2 的幂的最大采样率，保证解码后的宽高仍不小于请求尺寸。 */
object ThumbnailPolicy {
    const val THUMB_PX = 384

    fun computeInSampleSize(srcW: Int, srcH: Int, reqW: Int, reqH: Int): Int {
        if (srcW <= 0 || srcH <= 0 || reqW <= 0 || reqH <= 0) return 1
        var sample = 1
        while (srcW / (sample * 2) >= reqW && srcH / (sample * 2) >= reqH) {
            sample *= 2
        }
        return sample
    }
}
