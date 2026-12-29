package com.zenkit.gallery.domain

import java.time.YearMonth
import java.time.ZoneId

/** 月视图的一张月度卡片（封面 + 标题 + 该月全部媒体）。 */
data class TimelineMonth(
    val key: String,
    val year: Int,
    val month: Int,
    val title: String,
    val rangeLabel: String,
    val itemCount: Int,
    val cover: MediaItem,
    val items: List<MediaItem>,
)

/** 年视图的一张年度卡片（封面 + 年份 + 该年全部媒体）。 */
data class TimelineYear(
    val key: String,
    val year: Int,
    val title: String,
    val itemCount: Int,
    val cover: MediaItem,
    val items: List<MediaItem>,
)

/** 把媒体列表按本地日历聚合为月卡 / 年卡，组内与组间均按时间倒序。 */
object TimelineBuckets {

    fun months(items: List<MediaItem>, zone: ZoneId = ZoneId.systemDefault()): List<TimelineMonth> {
        if (items.isEmpty()) return emptyList()
        val grouped = LinkedHashMap<YearMonth, MutableList<MediaItem>>()
        for (item in TimelineGrouper.sortNewestFirst(items)) {
            val ym = YearMonth.from(DateRangeFormatter.dateOf(item, zone))
            grouped.getOrPut(ym) { ArrayList() }.add(item)
        }
        return grouped.map { (ym, list) ->
            TimelineMonth(
                key = "month-${ym.year}-${ym.monthValue}",
                year = ym.year,
                month = ym.monthValue,
                title = "${ym.monthValue}月",
                rangeLabel = DateRangeFormatter.daySpanText(list, zone),
                itemCount = list.size,
                cover = list.first(),
                items = list,
            )
        }
    }

    fun years(items: List<MediaItem>, zone: ZoneId = ZoneId.systemDefault()): List<TimelineYear> {
        if (items.isEmpty()) return emptyList()
        val grouped = LinkedHashMap<Int, MutableList<MediaItem>>()
        for (item in TimelineGrouper.sortNewestFirst(items)) {
            val year = DateRangeFormatter.dateOf(item, zone).year
            grouped.getOrPut(year) { ArrayList() }.add(item)
        }
        return grouped.map { (year, list) ->
            TimelineYear(
                key = "year-$year",
                year = year,
                title = "${year}年",
                itemCount = list.size,
                cover = list.first(),
                items = list,
            )
        }
    }
}
