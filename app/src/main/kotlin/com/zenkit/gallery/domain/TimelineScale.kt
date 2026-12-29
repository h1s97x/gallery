package com.zenkit.gallery.domain

/** 时间轴 / 查看器的缩放粒度：日、月、年。 */
enum class TimelineScale(val label: String) {
    DAY("日"),
    MONTH("月"),
    YEAR("年"),
    ;

    /** 放大一级（年 → 月 → 日，日已是最大）。 */
    fun zoomIn(): TimelineScale = when (this) {
        DAY -> DAY
        MONTH -> DAY
        YEAR -> MONTH
    }

    /** 缩小一级（日 → 月 → 年，年已是最小）。 */
    fun zoomOut(): TimelineScale = when (this) {
        DAY -> MONTH
        MONTH -> YEAR
        YEAR -> YEAR
    }

    /** 循环切换（照片页左下角圆钮）：日 → 月 → 年 → 日。 */
    fun next(): TimelineScale = when (this) {
        DAY -> MONTH
        MONTH -> YEAR
        YEAR -> DAY
    }

    companion object {
        val DEFAULT = DAY

        fun fromName(name: String?): TimelineScale? = entries.firstOrNull { it.name == name }
    }
}
