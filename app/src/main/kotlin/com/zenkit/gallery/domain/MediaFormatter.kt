package com.zenkit.gallery.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 媒体信息展示格式化：大小、时长、尺寸、日期、路径。 */
object MediaFormatter {
    private val sizeUnits = arrayOf("B", "KB", "MB", "GB", "TB")
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm", Locale.CHINA)

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        if (bytes < 1024L) return "$bytes B"
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024.0 && unit < sizeUnits.lastIndex) {
            value /= 1024.0
            unit++
        }
        val rounded = Math.round(value * 10.0) / 10.0
        val text = if (rounded == Math.floor(rounded) && rounded < 1e15) {
            rounded.toLong().toString()
        } else {
            rounded.toString()
        }
        return "$text ${sizeUnits[unit]}"
    }

    fun formatDuration(durationMs: Long): String {
        val totalSec = if (durationMs <= 0L) 0L else durationMs / 1000L
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return if (hours > 0L) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
        }
    }

    fun formatDimensions(width: Int, height: Int): String =
        if (width > 0 && height > 0) "$width × $height" else "未知"

    fun formatMegapixels(width: Int, height: Int): String? {
        if (width <= 0 || height <= 0) return null
        val mp = width.toDouble() * height.toDouble() / 1_000_000.0
        return String.format(Locale.ROOT, "%.1f MP", mp)
    }

    fun formatDateTime(epochSec: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        if (epochSec <= 0L) return "未知"
        return Instant.ofEpochSecond(epochSec).atZone(zone).format(dateTimeFormatter)
    }

    /** 把相对路径或内部存储绝对路径整理成简洁的文件夹路径，例如 `DCIM/Camera`。 */
    fun displayPath(relativePath: String): String {
        var path = relativePath.trim()
        if (path.isEmpty()) return "未知"
        path = path.removePrefix("/storage/emulated/0/")
            .removePrefix("storage/emulated/0/")
            .removePrefix("/sdcard/")
            .removePrefix("sdcard/")
        path = path.trim('/')
        if (path.isEmpty()) return "内部存储"
        return path
    }

    fun formatCount(count: Int): String = "$count 项"
}
