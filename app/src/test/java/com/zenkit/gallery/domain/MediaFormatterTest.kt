package com.zenkit.gallery.domain

import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MediaFormatterTest {

    @Test
    fun formatSize() {
        assertEquals("0 B", MediaFormatter.formatSize(0))
        assertEquals("0 B", MediaFormatter.formatSize(-1))
        assertEquals("512 B", MediaFormatter.formatSize(512))
        assertEquals("1023 B", MediaFormatter.formatSize(1023))
        assertEquals("1 KB", MediaFormatter.formatSize(1024))
        assertEquals("1.5 KB", MediaFormatter.formatSize(1536))
        assertEquals("1 MB", MediaFormatter.formatSize(1024L * 1024))
        assertEquals("2.5 GB", MediaFormatter.formatSize((2.5 * 1024 * 1024 * 1024).toLong()))
        assertEquals("1 TB", MediaFormatter.formatSize(1024L * 1024 * 1024 * 1024))
    }

    @Test
    fun formatDuration() {
        assertEquals("0:00", MediaFormatter.formatDuration(0))
        assertEquals("0:00", MediaFormatter.formatDuration(-5))
        assertEquals("0:05", MediaFormatter.formatDuration(5_900))
        assertEquals("0:59", MediaFormatter.formatDuration(59_999))
        assertEquals("1:00", MediaFormatter.formatDuration(60_000))
        assertEquals("1:02:05", MediaFormatter.formatDuration(3_725_000))
        assertEquals("10:00:00", MediaFormatter.formatDuration(36_000_000))
    }

    @Test
    fun formatDimensionsAndMegapixels() {
        assertEquals("未知", MediaFormatter.formatDimensions(0, 3000))
        assertEquals("未知", MediaFormatter.formatDimensions(4000, 0))
        assertEquals("4000 × 3000", MediaFormatter.formatDimensions(4000, 3000))
        assertEquals("12.0 MP", MediaFormatter.formatMegapixels(4000, 3000))
        assertEquals("2.1 MP", MediaFormatter.formatMegapixels(1920, 1080))
        assertNull(MediaFormatter.formatMegapixels(0, 0))
    }

    @Test
    fun formatDateTimeUsesChinesePattern() {
        assertEquals("未知", MediaFormatter.formatDateTime(0))
        assertEquals("未知", MediaFormatter.formatDateTime(-10))
        // epoch 1s = 1970-01-01 00:00:01 UTC，北京时间需 +8 小时
        assertEquals("1970年1月1日 00:00", MediaFormatter.formatDateTime(1, ZoneId.of("UTC")))
        assertEquals("1970年1月1日 08:00", MediaFormatter.formatDateTime(1, ZoneId.of("Asia/Shanghai")))
        // 1700000000 = 2023-11-14 22:13:20 UTC
        assertEquals("2023年11月15日 06:13", MediaFormatter.formatDateTime(1_700_000_000L, ZoneId.of("Asia/Shanghai")))
        assertEquals("2023年11月14日 22:13", MediaFormatter.formatDateTime(1_700_000_000L, ZoneId.of("UTC")))
    }

    @Test
    fun displayPathStripsStorageRoots() {
        assertEquals("未知", MediaFormatter.displayPath(""))
        assertEquals("未知", MediaFormatter.displayPath("   "))
        assertEquals("内部存储", MediaFormatter.displayPath("/storage/emulated/0/"))
        assertEquals("DCIM/Camera", MediaFormatter.displayPath("/storage/emulated/0/DCIM/Camera/"))
        assertEquals("DCIM/Camera", MediaFormatter.displayPath("DCIM/Camera/"))
        assertEquals("Pictures", MediaFormatter.displayPath("/sdcard/Pictures"))
        assertEquals("Download", MediaFormatter.displayPath("storage/emulated/0/Download"))
    }

    @Test
    fun formatCount() {
        assertEquals("5 项", MediaFormatter.formatCount(5))
        assertEquals("0 项", MediaFormatter.formatCount(0))
    }
}
