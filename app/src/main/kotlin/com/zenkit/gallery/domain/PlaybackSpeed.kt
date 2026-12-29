package com.zenkit.gallery.domain

/** 视频播放倍速档位：点按循环切换 0.5× / 1.0× / 1.5× / 2.0×。 */
enum class PlaybackSpeed(val multiplier: Float, val label: String) {
    X0_5(0.5f, "0.5×"),
    X1(1.0f, "1.0×"),
    X1_5(1.5f, "1.5×"),
    X2(2.0f, "2.0×"),
    ;

    fun next(): PlaybackSpeed = entries[(ordinal + 1) % entries.size]

    companion object {
        val DEFAULT = X1

        fun fromLabel(label: String?): PlaybackSpeed? = entries.firstOrNull { it.label == label }
    }
}
