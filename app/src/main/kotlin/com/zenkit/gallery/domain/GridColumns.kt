package com.zenkit.gallery.domain

/** 时间线网格密度（每行列数）。 */
enum class GridColumns(val columns: Int) {
    THREE(3),
    FOUR(4),
    FIVE(5),
    ;

    companion object {
        val DEFAULT = FOUR

        fun fromColumns(columns: Int): GridColumns =
            entries.firstOrNull { it.columns == columns } ?: DEFAULT
    }
}
