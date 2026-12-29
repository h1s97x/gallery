package com.zenkit.gallery.domain

/**
 * 平板 / 折叠屏展开态的自适应网格列数：
 * 手机保持用户设置的网格密度，中等宽度（≥600dp）至少 4 列，展开宽度（≥840dp）至少 5 列；
 * 相册卡片在手机为 2 列、中等宽度 3 列、展开宽度 4 列。
 */
object AdaptiveLayout {
    const val MEDIUM_WIDTH_DP = 600
    const val EXPANDED_WIDTH_DP = 840

    fun photoColumns(screenWidthDp: Int, preferredColumns: Int): Int = when {
        screenWidthDp >= EXPANDED_WIDTH_DP -> maxOf(preferredColumns, 5)
        screenWidthDp >= MEDIUM_WIDTH_DP -> maxOf(preferredColumns, 4)
        else -> preferredColumns
    }

    fun albumColumns(screenWidthDp: Int): Int = when {
        screenWidthDp >= EXPANDED_WIDTH_DP -> 4
        screenWidthDp >= MEDIUM_WIDTH_DP -> 3
        else -> 2
    }
}
