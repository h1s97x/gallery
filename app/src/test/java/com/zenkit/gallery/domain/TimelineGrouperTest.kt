package com.zenkit.gallery.domain

import com.zenkit.gallery.sampleItem
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TimelineGrouperTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val nowMillis = LocalDateTime.of(2026, 12, 28, 10, 0).atZone(zone).toInstant().toEpochMilli()

    private fun epochSec(dateTime: LocalDateTime): Long =
        dateTime.atZone(zone).toInstant().epochSecond

    @Test
    fun groupsByLocalDayNewestFirstWithRelativeTitles() {
        val todayMorning = sampleItem(1, dateAddedSec = epochSec(LocalDateTime.of(2026, 12, 28, 9, 0)))
        val todayDawn = sampleItem(2, dateAddedSec = epochSec(LocalDateTime.of(2026, 12, 28, 0, 30)))
        val yesterday = sampleItem(3, dateAddedSec = epochSec(LocalDateTime.of(2026, 12, 27, 23, 59)))
        val earlierThisYear = sampleItem(4, dateAddedSec = epochSec(LocalDateTime.of(2026, 3, 5, 12, 0)))
        val lastYear = sampleItem(5, dateAddedSec = epochSec(LocalDateTime.of(2025, 5, 1, 8, 0)))

        val days = TimelineGrouper.group(
            listOf(yesterday, lastYear, todayDawn, earlierThisYear, todayMorning),
            zone,
            nowMillis,
        )

        assertEquals(
            listOf("今天", "昨天", "3月5日 周四", "2025年5月1日 周四"),
            days.map { it.title },
        )
        assertEquals(listOf(1L, 2L), days[0].items.map { it.id })
        assertEquals(listOf(3L), days[1].items.map { it.id })
        assertEquals(listOf(4L), days[2].items.map { it.id })
        assertEquals(listOf(5L), days[3].items.map { it.id })
    }

    @Test
    fun yesterdayWinsOverYearBoundary() {
        val today = LocalDate.of(2026, 1, 1)
        assertEquals("昨天", TimelineGrouper.dayTitle(LocalDate.of(2025, 12, 31), today))
        assertEquals("2025年12月30日 周二", TimelineGrouper.dayTitle(LocalDate.of(2025, 12, 30), today))
    }

    @Test
    fun sameYearDateKeepsWeekday() {
        val today = LocalDate.of(2026, 12, 28)
        assertEquals("今天", TimelineGrouper.dayTitle(today, today))
        assertEquals("12月20日 周日", TimelineGrouper.dayTitle(LocalDate.of(2026, 12, 20), today))
    }

    @Test
    fun weekdaysAreChinese() {
        assertEquals("周一", TimelineGrouper.weekday(DayOfWeek.MONDAY))
        assertEquals("周二", TimelineGrouper.weekday(DayOfWeek.TUESDAY))
        assertEquals("周三", TimelineGrouper.weekday(DayOfWeek.WEDNESDAY))
        assertEquals("周四", TimelineGrouper.weekday(DayOfWeek.THURSDAY))
        assertEquals("周五", TimelineGrouper.weekday(DayOfWeek.FRIDAY))
        assertEquals("周六", TimelineGrouper.weekday(DayOfWeek.SATURDAY))
        assertEquals("周日", TimelineGrouper.weekday(DayOfWeek.SUNDAY))
    }

    @Test
    fun emptyInputReturnsEmpty() {
        assertTrue(TimelineGrouper.group(emptyList(), zone, nowMillis).isEmpty())
    }

    @Test
    fun sameTimestampOrdersByIdDesc() {
        val a = sampleItem(10, dateAddedSec = 1_700_000_000L)
        val b = sampleItem(11, dateAddedSec = 1_700_000_000L)
        val sorted = TimelineGrouper.sortNewestFirst(listOf(a, b))
        assertEquals(listOf(11L, 10L), sorted.map { it.id })
    }
}
