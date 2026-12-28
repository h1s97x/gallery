package com.zenkit.gallery.domain

/**
 * 把系统里的英文相册目录名映射为国内用户熟悉的中文名。
 * 没有命中的名称原样保留；空名归为「其他」。
 */
object BucketLabels {
    const val FALLBACK = "其他"

    private val rules: List<Pair<String, String>> = listOf(
        "screenrecord" to "录屏",
        "screen_record" to "录屏",
        "screenrecorder" to "录屏",
        "screenshot" to "截图",
        "截屏" to "截图",
        "截图" to "截图",
        "camera" to "相机",
        "dcim" to "相机",
        "weixin" to "微信",
        "wechat" to "微信",
        "micromsg" to "微信",
        "微信" to "微信",
        "qzone" to "QQ空间",
        "qq" to "QQ",
        "douyin" to "抖音",
        "aweme" to "抖音",
        "kuaishou" to "快手",
        "bilibili" to "哔哩哔哩",
        "weibo" to "微博",
        "sina" to "微博",
        "taobao" to "淘宝",
        "alipay" to "支付宝",
        "meitu" to "美图",
        "download" to "下载",
        "下载" to "下载",
        "telegram" to "Telegram",
        "picture" to "图片",
        "movies" to "视频",
        "video" to "视频",
        "gif" to "GIF",
    )

    fun displayName(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return FALLBACK
        val lower = trimmed.lowercase()
        val hit = rules.firstOrNull { (key, _) -> lower.contains(key) }
        return hit?.second ?: trimmed
    }
}
