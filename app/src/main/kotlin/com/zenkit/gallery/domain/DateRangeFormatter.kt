package com.zenkit.gallery.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 时间轴日期范围与标题文案：大标题下的日期范围头、月卡 / 年卡标题与查看器大日期浮层。 */
object DateRangeFormatter {

    /** 一组媒体覆盖的本地日期范围，例如「2026年12月28日至29日」。空列表返回空串。 */
    fun rangeText(items: List<MediaItem>, zone: ZoneId = ZoneId.systemDefault()): String {
        if (items.isEmpty()) return ""
        var min: LocalDate? = null
        var max: LocalDate? = null
        for (item in items) {
            val date = dateOf(item, zone)
            if (min == null || date.isBefore(min)) min = date
            if (max == null || date.isAfter(max)) max = date
        }
        val start = min ?: return ""
        val end = max ?: return ""
        return when {
            start == end -> "${start.year}年${start.monthValue}月${start.dayOfMonth}日"
            start.year != end.year ->
                "${start.year}年${start.monthValue}月${start.dayOfMonth}日至" +
                    "${end.year}年${end.monthValue}月${end.dayOfMonth}日"
            start.monthValue != end.monthValue ->
                "${start.year}年${start.monthValue}月${start.dayOfMonth}日至" +
                    "${end.monthValue}月${end.dayOfMonth}日"
            else ->
                "${start.year}年${start.monthValue}月${start.dayOfMonth}日至${end.dayOfMonth}日"
        }
    }

    /** 月卡副标题：同月内覆盖的日期跨度，例如「1日–31日」或单日「11日」。 */
    fun daySpanText(items: List<MediaItem>, zone: ZoneId = ZoneId.systemDefault()): String {
        val days = items.map { dateOf(it, zone).dayOfMonth }
        val min = days.minOrNull() ?: return ""
        val max = days.maxOrNull() ?: return ""
        return if (min == max) "${min}日" else "${min}日–${max}日"
    }

    /** 查看器大日期浮层：随日 / 月 / 年粒度变化。 */
    fun viewerDateText(item: MediaItem, scale: TimelineScale, zone: ZoneId = ZoneId.systemDefault()): String {
        val date = dateOf(item, zone)
        return when (scale) {
            TimelineScale.YEAR -> "${date.year}年"
            TimelineScale.MONTH -> "${date.year}年${date.monthValue}月"
            TimelineScale.DAY -> "${date.monthValue}月${date.dayOfMonth}日"
        }
    }

    fun dateOf(item: MediaItem, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochSecond(item.timelineSec).atZone(zone).toLocalDate()
}
