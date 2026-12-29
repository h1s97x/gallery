package com.zenkit.gallery.domain

/** 相册页的排序方式。 */
enum class AlbumSort(val label: String) {
    /** 最近有新增 / 拍摄的相册排前面（默认）。 */
    RECENT("最近更新"),

    /** 项目数量多的相册排前面。 */
    COUNT("项目最多"),

    /** 按相册显示名称排序（中文按拼音）。 */
    NAME("名称"),
    ;

    companion object {
        val DEFAULT = RECENT

        fun fromName(name: String?): AlbumSort =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
