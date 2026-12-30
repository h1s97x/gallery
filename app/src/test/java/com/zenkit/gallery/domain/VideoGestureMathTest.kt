package com.zenkit.gallery.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class VideoGestureMathTest {

    @Test
    fun doubleTapSidesSeekAndCenterDoesNothing() {
        assertEquals(VideoDoubleTap.SEEK_BACK, VideoGestureMath.doubleTap(10f, 900f))
        assertEquals(VideoDoubleTap.SEEK_BACK, VideoGestureMath.doubleTap(300f, 900f))
        assertEquals(VideoDoubleTap.NONE, VideoGestureMath.doubleTap(450f, 900f))
        assertEquals(VideoDoubleTap.SEEK_FORWARD, VideoGestureMath.doubleTap(600f, 900f))
        assertEquals(VideoDoubleTap.SEEK_FORWARD, VideoGestureMath.doubleTap(899f, 900f))
        assertEquals(VideoDoubleTap.NONE, VideoGestureMath.doubleTap(10f, 0f))
    }

    @Test
    fun seekTargetClampsToBoundsAndHandlesUnknownDuration() {
        assertEquals(15_000L, VideoGestureMath.seekTarget(5_000L, 60_000L, true))
        assertEquals(0L, VideoGestureMath.seekTarget(5_000L, 60_000L, false))
        assertEquals(60_000L, VideoGestureMath.seekTarget(55_000L, 60_000L, true))
        assertEquals(0L, VideoGestureMath.seekTarget(0L, 60_000L, false))
        assertEquals(10_000L, VideoGestureMath.seekTarget(0L, 0L, true))
        assertEquals(0L, VideoGestureMath.seekTarget(2_000L, 0L, false))
    }

    @Test
    fun verticalTargetUsesLeftBrightnessRightVolume() {
        assertEquals(VideoVerticalTarget.BRIGHTNESS, VideoGestureMath.verticalTarget(100f, 1000f))
        assertEquals(VideoVerticalTarget.BRIGHTNESS, VideoGestureMath.verticalTarget(499f, 1000f))
        assertEquals(VideoVerticalTarget.VOLUME, VideoGestureMath.verticalTarget(500f, 1000f))
        assertEquals(VideoVerticalTarget.VOLUME, VideoGestureMath.verticalTarget(900f, 1000f))
        assertEquals(VideoVerticalTarget.BRIGHTNESS, VideoGestureMath.verticalTarget(100f, 0f))
    }

    @Test
    fun verticalDragUpIncreasesAndDownDecreases() {
        assertEquals(0.6f, VideoGestureMath.adjustBrightness(0.4f, -200f, 1000f), 0.0001f)
        assertEquals(0.2f, VideoGestureMath.adjustVolume(0.4f, 200f, 1000f), 0.0001f)
        assertEquals(VideoGestureMath.MAX_BRIGHTNESS, VideoGestureMath.adjustBrightness(0.9f, -500f, 1000f))
        assertEquals(VideoGestureMath.MIN_BRIGHTNESS, VideoGestureMath.adjustBrightness(0.1f, 500f, 1000f))
        assertEquals(VideoGestureMath.MIN_VOLUME, VideoGestureMath.adjustVolume(0.1f, 500f, 1000f))
        assertEquals(0.4f, VideoGestureMath.adjustVolume(0.4f, -100f, 0f), 0.0001f)
    }
}
