package com.zenkit.gallery.domain

import com.zenkit.gallery.sampleItem
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class DateRangeFormatterTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun sec(y: Int, m: Int, d: Int): Long =
        LocalDateTime.of(y, m, d, 12, 0).atZone(zone).toEpochSecond()

    @Test
    fun rangeTextAcceptsUnsortedInputAndPicksMinMaxAcrossYears() {
        val a = sampleItem(1, dateAddedSec = sec(2026, 12, 28))
        val b = sampleItem(2, dateAddedSec = sec(2026, 12, 29))
        val c = sampleItem(3, dateAddedSec = sec(2026, 11, 3))
        val d = sampleItem(4, dateAddedSec = sec(2025, 12, 30))
        assertEquals("2025年12月30日至2026年12月29日", DateRangeFormatter.rangeText(listOf(a, d, b, c), zone))
        assertEquals("2026年11月3日至12月29日", DateRangeFormatter.rangeText(listOf(b, c, a), zone))
        assertEquals("2026年12月28日至29日", DateRangeFormatter.rangeText(listOf(b, a), zone))
        assertEquals("2026年12月28日", DateRangeFormatter.rangeText(listOf(a, a), zone))
    }

    @Test
    fun rangeTextHandlesMonthSpanAcrossAdjacentYears() {
        val dec = sampleItem(1, dateAddedSec = sec(2025, 12, 31))
        val jan = sampleItem(2, dateAddedSec = sec(2026, 1, 1))
        assertEquals("2025年12月31日至2026年1月1日", DateRangeFormatter.rangeText(listOf(dec, jan), zone))
    }

    @Test
    fun daySpanTextUsesMinAndMaxDaysAndHandlesEmpty() {
        val d1 = sampleItem(1, dateAddedSec = sec(2026, 12, 1))
        val d2 = sampleItem(2, dateAddedSec = sec(2026, 12, 28))
        val d3 = sampleItem(3, dateAddedSec = sec(2026, 12, 31))
        assertEquals("1日–31日", DateRangeFormatter.daySpanText(listOf(d2, d1, d3), zone))
        assertEquals("28日", DateRangeFormatter.daySpanText(listOf(d2), zone))
        assertEquals("", DateRangeFormatter.daySpanText(emptyList(), zone))
        assertEquals("", DateRangeFormatter.rangeText(emptyList(), zone))
    }

    @Test
    fun viewerDateTextCoversAllScalesAndTimezones() {
        val epoch = LocalDateTime.of(2025, 12, 31, 23, 30).toEpochSecond(ZoneOffset.UTC)
        val item = sampleItem(1, dateAddedSec = epoch)
        assertEquals("2025年12月31日", DateRangeFormatter.rangeText(listOf(item), ZoneOffset.UTC))
        assertEquals("31日", DateRangeFormatter.daySpanText(listOf(item), ZoneOffset.UTC))
        assertEquals("12月31日", DateRangeFormatter.viewerDateText(item, TimelineScale.DAY, ZoneOffset.UTC))
        assertEquals("2025年12月", DateRangeFormatter.viewerDateText(item, TimelineScale.MONTH, ZoneOffset.UTC))
        assertEquals("2025年", DateRangeFormatter.viewerDateText(item, TimelineScale.YEAR, ZoneOffset.UTC))

        assertEquals("1日", DateRangeFormatter.daySpanText(listOf(item), zone))
        assertEquals("1月1日", DateRangeFormatter.viewerDateText(item, TimelineScale.DAY, zone))
        assertEquals("2026年1月", DateRangeFormatter.viewerDateText(item, TimelineScale.MONTH, zone))
        assertEquals("2026年", DateRangeFormatter.viewerDateText(item, TimelineScale.YEAR, zone))
    }

    @Test
    fun dateOfConvertsTimelineSecWithZone() {
        val epoch = LocalDateTime.of(2026, 6, 15, 16, 0).toEpochSecond(ZoneOffset.UTC)
        val item = sampleItem(1, dateAddedSec = epoch)
        assertEquals(LocalDate.of(2026, 6, 15), DateRangeFormatter.dateOf(item, ZoneOffset.UTC))
        assertEquals(LocalDate.of(2026, 6, 16), DateRangeFormatter.dateOf(item, zone), "东八区已跨到次日")
    }
}
