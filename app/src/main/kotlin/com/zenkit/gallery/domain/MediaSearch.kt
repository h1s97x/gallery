package com.zenkit.gallery.domain

import java.time.Instant
import java.time.ZoneId

/** 本地媒体搜索：按空白拆词，所有词都命中才算匹配（AND），不访问网络或索引服务。 */
object MediaSearch {

    fun tokens(query: String): List<String> =
        query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }

    fun filter(
        items: List<MediaItem>,
        query: String,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<MediaItem> {
        val tokens = tokens(query)
        if (tokens.isEmpty()) return items
        return items.filter { matches(it, tokens, zone) }
    }

    fun matches(
        item: MediaItem,
        query: String,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Boolean {
        val tokens = tokens(query)
        if (tokens.isEmpty()) return true
        return matches(item, tokens, zone)
    }

    private fun matches(item: MediaItem, tokens: List<String>, zone: ZoneId): Boolean {
        val text = haystack(item, zone)
        return tokens.all { text.contains(it) }
    }

    /** 搜索文本：文件名、相册名（中英文）、相对路径、MIME、类型标签与多格式日期。 */
    fun haystack(item: MediaItem, zone: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochSecond(item.timelineSec).atZone(zone).toLocalDate()
        val dateText = listOf(
            "${date.year}年${date.monthValue}月${date.dayOfMonth}日",
            "${date.year}-${two(date.monthValue)}-${two(date.dayOfMonth)}",
            "${date.year}/${date.monthValue}/${date.dayOfMonth}",
            "${date.monthValue}月${date.dayOfMonth}日",
        ).joinToString(" ")
        return listOf(
            item.displayName,
            item.albumLabel,
            item.bucketName,
            item.relativePath,
            item.mimeType,
            typeLabel(item),
            dateText,
        ).joinToString(" ").lowercase()
    }

    /** 类型关键词标签：支持搜「视频」「图片」「GIF」「实况」「动态照片」「全景」。 */
    fun typeLabel(item: MediaItem): String = when {
        item.isVideo -> "视频"
        MediaClassifier.isGif(item) -> "图片 GIF 动图"
        MediaClassifier.isLivePhoto(item) -> "图片 实况照片 动态照片"
        MediaClassifier.isPanorama(item) -> "图片 全景"
        else -> "图片"
    }

    private fun two(value: Int): String = value.toString().padStart(2, '0')
}
