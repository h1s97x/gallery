package com.zenkit.gallery.domain

import com.zenkit.gallery.sampleItem
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class TimelineBucketsTest {

    private val shanghai = ZoneId.of("Asia/Shanghai")

    private fun sec(y: Int, m: Int, d: Int, h: Int = 12): Long =
        LocalDateTime.of(y, m, d, h, 0).atZone(shanghai).toEpochSecond()

    @Test
    fun monthsSortUnsortedInputAndKeepNewestAsCover() {
        val items = listOf(
            sampleItem(1, dateAddedSec = sec(2026, 12, 3)),
            sampleItem(2, dateAddedSec = sec(2026, 12, 28)),
            sampleItem(3, dateAddedSec = sec(2026, 11, 15)),
            sampleItem(4, dateAddedSec = sec(2026, 12, 11)),
        )
        val months = TimelineBuckets.months(items, shanghai)
        assertEquals(listOf("month-2026-12", "month-2026-11"), months.map { it.key })
        val dec = months.first()
        assertEquals(listOf(2L, 4L, 1L), dec.items.map { it.id })
        assertEquals(2L, dec.cover.id)
        assertEquals(3, dec.items.size)
        assertEquals("3日–28日", dec.rangeLabel)
        assertEquals(11, months.last().month)
        assertEquals(1, months.last().itemCount)
        assertEquals("15日", months.last().rangeLabel)
    }

    @Test
    fun singleItemMonthAndYearLabels() {
        val only = sampleItem(1, dateAddedSec = sec(2026, 1, 9), isVideo = true)
        val month = TimelineBuckets.months(listOf(only), shanghai).single()
        assertEquals("1月", month.title)
        assertEquals(2026, month.year)
        assertEquals(1, month.itemCount)
        assertEquals("9日", month.rangeLabel)
        assertEquals(only, month.cover)

        val year = TimelineBuckets.years(listOf(only), shanghai).single()
        assertEquals("2026年", year.title)
        assertEquals("year-2026", year.key)
        assertEquals(listOf(only), year.items)
    }

    @Test
    fun yearsSpanMultipleYearsAndSortNewestFirst() {
        val items = listOf(
            sampleItem(1, dateAddedSec = sec(2024, 5, 1)),
            sampleItem(2, dateAddedSec = sec(2026, 2, 1)),
            sampleItem(3, dateAddedSec = sec(2025, 8, 1)),
            sampleItem(4, dateAddedSec = sec(2026, 12, 1)),
            sampleItem(5, dateAddedSec = sec(2024, 12, 1)),
        )
        val years = TimelineBuckets.years(items, shanghai)
        assertEquals(listOf(2026, 2025, 2024), years.map { it.year })
        assertEquals(listOf("2026年", "2025年", "2024年"), years.map { it.title })
        assertEquals(listOf(2, 1, 2), years.map { it.itemCount })
        assertEquals(listOf(4L, 2L), years.first().items.map { it.id })
        assertEquals(4L, years.first().cover.id)
        assertEquals(listOf(5L, 1L), years.last().items.map { it.id })
    }

    @Test
    fun bucketsDependOnTimezoneOfTimeline() {
        // 2025-12-31 23:30 UTC：UTC 下属于 2025 年 12 月，上海时间已是 2026 年 1 月 1 日
        val epoch = LocalDateTime.of(2025, 12, 31, 23, 30).toEpochSecond(ZoneOffset.UTC)
        val item = sampleItem(1, dateAddedSec = epoch)

        val utcMonths = TimelineBuckets.months(listOf(item), ZoneOffset.UTC)
        assertEquals(2025, utcMonths.single().year)
        assertEquals(12, utcMonths.single().month)
        assertEquals("12月", utcMonths.single().title)
        assertEquals("31日", utcMonths.single().rangeLabel)

        val cnMonths = TimelineBuckets.months(listOf(item), shanghai)
        assertEquals(2026, cnMonths.single().year)
        assertEquals(1, cnMonths.single().month)
        assertEquals("1日", cnMonths.single().rangeLabel)
        assertEquals(listOf(2026), TimelineBuckets.years(listOf(item), shanghai).map { it.year })
    }
}
