package com.zenkit.gallery.domain

import com.zenkit.gallery.sampleItem
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TimelineScaleTest {

    @Test
    fun zoomInAndOutWalkTheThreeSteps() {
        assertEquals(TimelineScale.DAY, TimelineScale.MONTH.zoomIn())
        assertEquals(TimelineScale.MONTH, TimelineScale.YEAR.zoomIn())
        assertEquals(TimelineScale.DAY, TimelineScale.DAY.zoomIn())
        assertEquals(TimelineScale.MONTH, TimelineScale.DAY.zoomOut())
        assertEquals(TimelineScale.YEAR, TimelineScale.MONTH.zoomOut())
        assertEquals(TimelineScale.YEAR, TimelineScale.YEAR.zoomOut())
    }

    @Test
    fun nextCyclesDayMonthYear() {
        assertEquals(TimelineScale.MONTH, TimelineScale.DAY.next())
        assertEquals(TimelineScale.YEAR, TimelineScale.MONTH.next())
        assertEquals(TimelineScale.DAY, TimelineScale.YEAR.next())
    }

    @Test
    fun fromNameParsesKnownNamesOnly() {
        TimelineScale.entries.forEach { assertEquals(it, TimelineScale.fromName(it.name)) }
        assertNull(TimelineScale.fromName("WEEK"))
        assertNull(TimelineScale.fromName(null))
    }

    @Test
    fun rangeTextFormatsSameDaySameYearAndCrossYear() {
        val zone = ZoneId.of("Asia/Shanghai")
        fun sec(y: Int, m: Int, d: Int) =
            LocalDateTime.of(y, m, d, 12, 0).atZone(zone).toEpochSecond()
        val a = sampleItem(1, dateAddedSec = sec(2026, 12, 28))
        val b = sampleItem(2, dateAddedSec = sec(2026, 12, 29))
        val c = sampleItem(3, dateAddedSec = sec(2026, 11, 3))
        val d = sampleItem(4, dateAddedSec = sec(2025, 12, 30))

        assertEquals("2026年12月28日", DateRangeFormatter.rangeText(listOf(a), zone))
        assertEquals("2026年12月28日至29日", DateRangeFormatter.rangeText(listOf(a, b), zone))
        assertEquals("2026年11月3日至12月29日", DateRangeFormatter.rangeText(listOf(a, b, c), zone))
        assertEquals("2025年12月30日至2026年12月29日", DateRangeFormatter.rangeText(listOf(a, b, c, d), zone))
        assertEquals("", DateRangeFormatter.rangeText(emptyList(), zone))
    }

    @Test
    fun daySpanAndViewerDateFollowScale() {
        val zone = ZoneId.of("Asia/Shanghai")
        fun sec(y: Int, m: Int, d: Int) =
            LocalDateTime.of(y, m, d, 12, 0).atZone(zone).toEpochSecond()
        val a = sampleItem(1, dateAddedSec = sec(2026, 12, 11))
        val b = sampleItem(2, dateAddedSec = sec(2026, 12, 28))
        assertEquals("11日", DateRangeFormatter.daySpanText(listOf(a), zone))
        assertEquals("11日–28日", DateRangeFormatter.daySpanText(listOf(a, b), zone))

        assertEquals("2026年", DateRangeFormatter.viewerDateText(a, TimelineScale.YEAR, zone))
        assertEquals("2026年12月", DateRangeFormatter.viewerDateText(a, TimelineScale.MONTH, zone))
        assertEquals("12月11日", DateRangeFormatter.viewerDateText(a, TimelineScale.DAY, zone))
    }

    @Test
    fun bucketsGroupByMonthAndYearNewestFirst() {
        val zone = ZoneId.of("Asia/Shanghai")
        fun sec(y: Int, m: Int, d: Int) =
            LocalDateTime.of(y, m, d, 12, 0).atZone(zone).toEpochSecond()
        val items = listOf(
            sampleItem(1, dateAddedSec = sec(2025, 6, 1)),
            sampleItem(2, dateAddedSec = sec(2026, 12, 28)),
            sampleItem(3, dateAddedSec = sec(2026, 12, 11)),
            sampleItem(4, dateAddedSec = sec(2026, 11, 5)),
        )
        val months = TimelineBuckets.months(items, zone)
        assertEquals(listOf("12月", "11月", "6月"), months.map { it.title })
        assertEquals(listOf(2026, 2026, 2025), months.map { it.year })
        assertEquals(listOf(2, 1, 1), months.map { it.itemCount })
        assertEquals(listOf(2L, 4L, 1L), months.map { it.cover.id })
        assertEquals("11日–28日", months.first().rangeLabel)
        assertEquals("month-2026-12", months.first().key)

        val years = TimelineBuckets.years(items, zone)
        assertEquals(listOf("2026年", "2025年"), years.map { it.title })
        assertEquals(listOf(3, 1), years.map { it.itemCount })
        assertEquals(2L, years.first().cover.id)
        assertEquals(listOf(2L, 3L, 4L), years.first().items.map { it.id })
    }

    @Test
    fun bucketsHandleEmptyInput() {
        assertEquals(emptyList(), TimelineBuckets.months(emptyList()))
        assertEquals(emptyList(), TimelineBuckets.years(emptyList()))
    }
}
