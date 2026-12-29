package com.zenkit.gallery.domain

/**
 * 媒体库写回命名：同目录重名时在扩展名前追加「 (1)」「 (2)」…
 * 忽略大小写判重（部分外置存储大小写不敏感），并去掉文件名里的路径分隔符。
 */
object RestoreNaming {
    fun uniqueName(displayName: String, fallbackBase: String, taken: Set<String>): String {
        val raw = displayName.trim()
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .ifBlank { fallbackBase }
        val takenLower = taken.mapTo(HashSet()) { it.lowercase() }
        if (raw.lowercase() !in takenLower) return raw
        val dot = raw.lastIndexOf('.')
        val hasExt = dot > 0 && dot < raw.length - 1
        val base = if (hasExt) raw.substring(0, dot) else raw
        val ext = if (hasExt) raw.substring(dot) else ""
        var index = 1
        while (true) {
            val candidate = "$base ($index)$ext"
            if (candidate.lowercase() !in takenLower) return candidate
            index++
        }
    }
}
