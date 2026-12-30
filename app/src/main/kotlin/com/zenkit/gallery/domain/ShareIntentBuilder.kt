package com.zenkit.gallery.domain

/** 一条待分享的媒体：目标 content/文件 URI 与 MIME 类型。 */
data class ShareTarget(val uri: String, val mimeType: String)

/** 分享动作的纯数据描述，由界面层转成 Android Intent。 */
data class ShareSpec(
    val action: String,
    val mimeType: String,
    val uris: List<String>,
    val title: String,
)

/**
 * 把选中的媒体列表组装成系统分享规格：
 * 单项走 ACTION_SEND，多项走 ACTION_SEND_MULTIPLE；MIME 一致沿用，混合类型退化为 * / *。
 */
object ShareIntentBuilder {
    const val ACTION_SEND = "android.intent.action.SEND"
    const val ACTION_SEND_MULTIPLE = "android.intent.action.SEND_MULTIPLE"
    const val FALLBACK_MIME = "*/*"
    const val DEFAULT_TITLE = "分享到"

    fun build(targets: List<ShareTarget>, title: String = DEFAULT_TITLE): ShareSpec? {
        val valid = targets.mapNotNull { target ->
            val uri = target.uri.trim()
            if (uri.isEmpty()) null else ShareTarget(uri, normalizeMime(target.mimeType))
        }
        if (valid.isEmpty()) return null
        val mime = valid.map { it.mimeType }.distinct().singleOrNull() ?: FALLBACK_MIME
        val action = if (valid.size == 1) ACTION_SEND else ACTION_SEND_MULTIPLE
        return ShareSpec(
            action = action,
            mimeType = mime,
            uris = valid.map { it.uri },
            title = title.trim().ifEmpty { DEFAULT_TITLE },
        )
    }

    fun normalizeMime(raw: String): String {
        val mime = raw.trim().lowercase()
        return if (mime.isEmpty() || '/' !in mime || mime.startsWith("/") || mime.endsWith("/")) {
            FALLBACK_MIME
        } else {
            mime
        }
    }
}

/** 私密文件导出分享时的安全文件名：去掉路径分隔符与穿越片段，空名回退到带扩展名的默认名。 */
object ShareNaming {
    private const val MAX_NAME_LENGTH = 96

    fun safeSegment(value: String, fallback: String): String =
        value.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.ifEmpty { fallback }

    fun fileName(displayName: String, mimeType: String, fallbackBase: String): String {
        val raw = displayName.substringAfterLast('/').substringAfterLast('\\').trim()
        val cleaned = raw.filter { it != '\u0000' && it != '\n' && it != '\r' }
        val usable = cleaned.isNotEmpty() && cleaned != "." && cleaned != ".." && !cleaned.startsWith(".")
        if (usable) return cleaned.take(MAX_NAME_LENGTH)
        val base = safeSegment(fallbackBase, "share")
        val ext = extensionFor(mimeType)
        return if (ext.isEmpty()) base else "$base.$ext"
    }

    fun extensionFor(mimeType: String): String = when (mimeType.trim().lowercase()) {
        "image/jpeg", "image/jpg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        "image/heic", "image/heif" -> "heic"
        "video/mp4" -> "mp4"
        "video/quicktime" -> "mov"
        "video/webm" -> "webm"
        else -> "bin"
    }
}
