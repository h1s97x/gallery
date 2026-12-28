package com.zenkit.gallery.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class GridColumnsTest {

    @Test
    fun mapsKnownColumnCounts() {
        assertEquals(GridColumns.THREE, GridColumns.fromColumns(3))
        assertEquals(GridColumns.FOUR, GridColumns.fromColumns(4))
        assertEquals(GridColumns.FIVE, GridColumns.fromColumns(5))
    }

    @Test
    fun unknownFallsBackToDefault() {
        assertEquals(GridColumns.DEFAULT, GridColumns.fromColumns(0))
        assertEquals(GridColumns.DEFAULT, GridColumns.fromColumns(2))
        assertEquals(GridColumns.DEFAULT, GridColumns.fromColumns(99))
        assertEquals(4, GridColumns.DEFAULT.columns)
    }
}
