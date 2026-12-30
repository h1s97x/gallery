package com.zenkit.gallery.domain

/** 视频页双击手势的落点。 */
enum class VideoDoubleTap {
    SEEK_BACK,
    SEEK_FORWARD,
    NONE,
}

/** 视频页上下滑动调节的目标：左半屏亮度，右半屏音量。 */
enum class VideoVerticalTarget {
    BRIGHTNESS,
    VOLUME,
}

/**
 * 视频手势的纯计算：双击左右跳转 10 秒、上下滑动按屏幕高度比例调节亮度 / 音量。
 * 不依赖 Android，便于 JVM 单测。
 */
object VideoGestureMath {
    const val SEEK_STEP_MS = 10_000L
    const val MIN_BRIGHTNESS = 0.01f
    const val MAX_BRIGHTNESS = 1f
    const val MIN_VOLUME = 0f
    const val MAX_VOLUME = 1f

    /** 双击位置：左右各 1/3 触发快退 / 快进，中间区域不跳转。 */
    fun doubleTap(x: Float, width: Float): VideoDoubleTap {
        if (width <= 0f) return VideoDoubleTap.NONE
        val fraction = x / width
        return when {
            fraction <= 1f / 3f -> VideoDoubleTap.SEEK_BACK
            fraction >= 2f / 3f -> VideoDoubleTap.SEEK_FORWARD
            else -> VideoDoubleTap.NONE
        }
    }

    /** 计算跳转后的播放位置（毫秒），夹在 0..duration；时长未知时只保证不小于 0。 */
    fun seekTarget(positionMs: Long, durationMs: Long, forward: Boolean): Long {
        val delta = if (forward) SEEK_STEP_MS else -SEEK_STEP_MS
        val target = positionMs + delta
        val max = if (durationMs > 0L) durationMs else Long.MAX_VALUE
        return target.coerceIn(0L, max)
    }

    fun verticalTarget(x: Float, width: Float): VideoVerticalTarget =
        if (width > 0f && x >= width / 2f) VideoVerticalTarget.VOLUME else VideoVerticalTarget.BRIGHTNESS

    /**
     * 按竖直拖动距离调节 0..1 的亮度 / 音量：向上拖动（dragDeltaY 为负）增加，
     * 拖动整个屏幕高度对应变化 100%，结果夹在 min..max。
     */
    fun adjustFraction(
        current: Float,
        dragDeltaY: Float,
        height: Float,
        min: Float,
        max: Float,
    ): Float {
        if (height <= 0f) return current.coerceIn(min, max)
        val delta = -dragDeltaY / height
        return (current + delta).coerceIn(min, max)
    }

    fun adjustBrightness(current: Float, dragDeltaY: Float, height: Float): Float =
        adjustFraction(current, dragDeltaY, height, MIN_BRIGHTNESS, MAX_BRIGHTNESS)

    fun adjustVolume(current: Float, dragDeltaY: Float, height: Float): Float =
        adjustFraction(current, dragDeltaY, height, MIN_VOLUME, MAX_VOLUME)
}
