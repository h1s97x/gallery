package com.zenkit.gallery.domain

/**
 * 相册重命名 / 新建 / 移动的纯逻辑规则：
 * - 本地校验相册名（不允许空名、路径分隔符、系统保留字符与非法控制字符）；
 * - 把媒体迁移到的目标相对目录收敛到 MediaStore 允许的顶层目录（图片 Pictures / 视频 Movies）；
 * - 把「新建相册」的空相册占位合并进相册列表，等真实目录出现后自动隐藏占位。
 */
object AlbumEditPolicy {
    const val MAX_NAME_LENGTH = 40
    private const val INVALID_CHARS = "/\\:*?\"<>|"

    /** 校验相册名；通过返回 null，否则返回面向用户的中文错误提示。 */
    fun validateName(raw: String): String? {
        val name = raw.trim()
        if (name.isEmpty()) return "请输入相册名"
        if (name.length > MAX_NAME_LENGTH) return "相册名不能超过 $MAX_NAME_LENGTH 个字"
        if (name == "." || name == "..") return "相册名无效"
        if (name.any { it in INVALID_CHARS }) return "相册名不能包含 / \\ : * ? \" < > |"
        if (name.any { it.code < 0x20 }) return "相册名包含无效字符"
        if (name.endsWith(".") || name.endsWith(" ")) return "相册名不能以空格或句点结尾"
        return null
    }

    /**
     * 计算写入 MediaStore 的 RELATIVE_PATH。
     * - rename=true：保留原顶层目录（如 DCIM/），只替换相册这一段；
     * - rename=false：移动时按媒体类型放入 Pictures/<相册>/ 或 Movies/<相册>/。
     * 路径缺失时回退到对应类型的默认顶层目录。
     */
    fun targetRelativePath(
        relativePath: String,
        isVideo: Boolean,
        albumName: String,
        rename: Boolean,
    ): String {
        val name = albumName.trim()
        val fallbackRoot = if (isVideo) "Movies" else "Pictures"
        if (!rename) return "$fallbackRoot/$name/"
        val normalized = relativePath.trim().trim('/')
        val root = normalized.substringBefore('/', "").ifBlank { fallbackRoot }
        return "$root/$name/"
    }

    /** 新建相册占位使用的负数 bucketId，避免与 MediaStore 真实 bucket 冲突。 */
    fun placeholderBucketId(name: String): Long {
        val hash = name.trim().lowercase().hashCode().toLong().and(0x7fffffffL)
        return -(hash + 1L)
    }

    /**
     * 把用户新建的空相册占位合并到真实相册列表：
     * 已是真实相册（按显示名或原始目录名匹配）的占位不再显示。
     */
    fun mergePlaceholders(
        albums: List<Album>,
        placeholders: List<String>,
        sort: AlbumSort,
    ): List<Album> {
        if (placeholders.isEmpty()) return albums
        val realNames = albums.flatMap { listOf(it.name.trim().lowercase(), it.rawName.trim().lowercase()) }.toSet()
        val extra = placeholders
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.lowercase() !in realNames }
            .distinctBy { it.lowercase() }
            .map { name ->
                Album(
                    bucketId = placeholderBucketId(name),
                    name = name,
                    rawName = name,
                    itemCount = 0,
                    coverId = 0L,
                    coverIsVideo = false,
                    latestDateSec = 0L,
                )
            }
        return AlbumGrouper.sort(albums + extra, sort)
    }

    /** 读取用编码：每行一个相册名，过滤空行与重复项。 */
    fun parseCustomAlbums(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && validateName(it) == null }
            .distinctBy { it.lowercase() }
            .toList()
    }

    fun encodeCustomAlbums(albums: List<String>): String =
        albums.map { it.trim() }
            .filter { it.isNotEmpty() && validateName(it) == null }
            .distinctBy { it.lowercase() }
            .joinToString("\n")
}
