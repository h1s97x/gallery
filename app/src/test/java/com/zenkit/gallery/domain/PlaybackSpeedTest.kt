package com.zenkit.gallery.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PlaybackSpeedTest {

    @Test
    fun nextCyclesThroughAllSpeeds() {
        assertEquals(PlaybackSpeed.X1_5, PlaybackSpeed.X1.next())
        assertEquals(PlaybackSpeed.X2, PlaybackSpeed.X1_5.next())
        assertEquals(PlaybackSpeed.X0_5, PlaybackSpeed.X2.next())
        assertEquals(PlaybackSpeed.X1, PlaybackSpeed.X0_5.next())
    }

    @Test
    fun multipliersAndLabelsAreDistinct() {
        assertEquals(listOf(0.5f, 1.0f, 1.5f, 2.0f), PlaybackSpeed.entries.map { it.multiplier })
        assertEquals(4, PlaybackSpeed.entries.map { it.label }.toSet().size)
        assertEquals(PlaybackSpeed.X1, PlaybackSpeed.DEFAULT)
    }

    @Test
    fun fromLabelMatchesKnownLabelsOnly() {
        PlaybackSpeed.entries.forEach { speed ->
            assertEquals(speed, PlaybackSpeed.fromLabel(speed.label))
        }
        assertNull(PlaybackSpeed.fromLabel("3.0×"))
        assertNull(PlaybackSpeed.fromLabel(null))
    }
}
