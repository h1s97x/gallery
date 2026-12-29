package com.zenkit.gallery.domain

/** 桌面长按快捷方式：由启动 Intent 的 action 映射到应用内目标页面。 */
enum class LauncherShortcut(val action: String) {
    FAVORITES("com.zenkit.gallery.action.SHOW_FAVORITES"),
    VIDEOS("com.zenkit.gallery.action.SHOW_VIDEOS"),
    ALBUMS("com.zenkit.gallery.action.SHOW_ALBUMS"),
    ;

    companion object {
        /** 未知或普通启动 action 返回 null，不影响正常打开。 */
        fun fromAction(action: String?): LauncherShortcut? =
            entries.firstOrNull { it.action == action }
    }
}
