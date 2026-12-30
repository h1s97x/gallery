package com.zenkit.gallery.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 日期索引中的一天：日期 + 该日媒体数量。 */
data class DateIndexDay(
    val epochDay: Long,
    val date: LocalDate,
    val count: Int,
)

/** 日期索引中的一个月，天内按日期倒序。 */
data class DateIndexMonth(
    val year: Int,
    val month: Int,
    val days: List<DateIndexDay>,
) {
    val count: Int get() = days.sumOf { it.count }
}

/** 日期索引中的一年，月内按月份倒序。 */
data class DateIndexYear(
    val year: Int,
    val months: List<DateIndexMonth>,
) {
    val count: Int get() = months.sumOf { it.count }
}

/** 时间线日期快速定位：从媒体列表构建年 / 月 / 日索引，并计算日视图网格中的跳转下标。 */
object DateJumpIndex {

    fun build(
        items: List<MediaItem>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<DateIndexYear> {
        if (items.isEmpty()) return emptyList()
        val counts = LinkedHashMap<LocalDate, Int>()
        for (item in TimelineGrouper.sortNewestFirst(items)) {
            val date = Instant.ofEpochSecond(item.timelineSec).atZone(zone).toLocalDate()
            counts[date] = (counts[date] ?: 0) + 1
        }
        val years = LinkedHashMap<Int, LinkedHashMap<Int, MutableList<DateIndexDay>>>()
        for ((date, count) in counts) {
            val months = years.getOrPut(date.year) { LinkedHashMap() }
            months.getOrPut(date.monthValue) { ArrayList() }
                .add(DateIndexDay(epochDay = date.toEpochDay(), date = date, count = count))
        }
        return years.map { (year, months) ->
            DateIndexYear(
                year = year,
                months = months.map { (month, days) -> DateIndexMonth(year, month, days) },
            )
        }
    }

    /**
     * 目标日期在 MediaGrid 懒加载序列中的条目下标（含按需出现的日期头），
     * 与 MediaGrid 的 item 顺序（日期头 → 当日条目）保持一致；找不到返回 null。
     */
    fun gridIndex(
        days: List<TimelineDay>,
        epochDay: Long,
        showHeaders: Boolean,
    ): Int? {
        var index = 0
        for (day in days) {
            if (day.epochDay == epochDay) return index
            index += (if (showHeaders) 1 else 0) + day.items.size
        }
        return null
    }
}
