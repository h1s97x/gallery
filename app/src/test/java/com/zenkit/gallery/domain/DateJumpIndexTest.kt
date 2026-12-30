package com.zenkit.gallery.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DateJumpIndexTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun item(id: Long, date: LocalDate): MediaItem {
        val sec = LocalDateTime.of(date.year, date.monthValue, date.dayOfMonth, 12, 0)
            .atZone(zone).toInstant().epochSecond
        return MediaItem(
            id = id,
            isVideo = false,
            displayName = "IMG_$id.jpg",
            mimeType = "image/jpeg",
            dateAddedSec = sec,
            dateModifiedSec = sec,
            sizeBytes = 100L,
            width = 100,
            height = 100,
            durationMs = 0L,
            bucketId = 1L,
            bucketName = "Camera",
            relativePath = "DCIM/Camera/",
        )
    }

    @Test
    fun buildsYearMonthDayIndexNewestFirstWithCounts() {
        val items = listOf(
            item(1L, LocalDate.of(2025, 3, 1)),
            item(2L, LocalDate.of(2026, 12, 25)),
            item(3L, LocalDate.of(2026, 12, 25)),
            item(4L, LocalDate.of(2026, 11, 3)),
        )
        val index = DateJumpIndex.build(items, zone)
        assertEquals(listOf(2026, 2025), index.map { it.year })
        assertEquals(3, index.first().count)

        val dec = index.first().months.first()
        assertEquals(12, dec.month)
        assertEquals(2, dec.count)
        assertEquals(LocalDate.of(2026, 12, 25).toEpochDay(), dec.days.single().epochDay)
        assertEquals(2, dec.days.single().count)

        val nov = index.first().months[1]
        assertEquals(11, nov.month)
        assertEquals(1, nov.count)
        assertTrue(index[1].months.single().days.single().epochDay == LocalDate.of(2025, 3, 1).toEpochDay())
    }

    @Test
    fun gridIndexAccountsForDayHeadersAndItemCounts() {
        val day1 = LocalDate.of(2026, 12, 25).toEpochDay()
        val day2 = LocalDate.of(2026, 12, 24).toEpochDay()
        val day3 = LocalDate.of(2026, 12, 23).toEpochDay()
        val days = listOf(
            TimelineDay(day1, "今天", listOf(item(1L, LocalDate.of(2026, 12, 25)), item(2L, LocalDate.of(2026, 12, 25)))),
            TimelineDay(day2, "昨天", listOf(item(3L, LocalDate.of(2026, 12, 24)))),
            TimelineDay(day3, "12月23日", listOf(item(4L, LocalDate.of(2026, 12, 23)))),
        )
        // showHeaders=true：day1 头=0 条目=1,2；day2 头=3；day3 头=5
        assertEquals(0, DateJumpIndex.gridIndex(days, day1, showHeaders = true))
        assertEquals(3, DateJumpIndex.gridIndex(days, day2, showHeaders = true))
        assertEquals(5, DateJumpIndex.gridIndex(days, day3, showHeaders = true))
        // showHeaders=false：day1 条目=0,1；day2=2；day3=3
        assertEquals(0, DateJumpIndex.gridIndex(days, day1, showHeaders = false))
        assertEquals(2, DateJumpIndex.gridIndex(days, day2, showHeaders = false))
        assertEquals(3, DateJumpIndex.gridIndex(days, day3, showHeaders = false))
        assertNull(DateJumpIndex.gridIndex(days, 12345L, showHeaders = true))
    }

    @Test
    fun emptyItemsProduceEmptyIndex() {
        assertTrue(DateJumpIndex.build(emptyList(), zone).isEmpty())
    }
}
