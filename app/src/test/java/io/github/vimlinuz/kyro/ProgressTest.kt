package io.github.vimlinuz.kyro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressTest {
    @Test fun scalesWithWidthAndPlaybackSpeed() {
        assertEquals(300L, progressDelay(180000, 0, 600, 1f, true))
        assertEquals(150L, progressDelay(180000, 0, 600, 2f, true))
        assertEquals(600L, progressDelay(180000, 0, 300, 1f, false))
        assertEquals(16L, progressDelay(1000, 0, 600, 1f, true))
    }

    @Test fun avoidsRedrawingLongTracksUnlessTimesAreVisible() {
        assertEquals(6000L, progressDelay(3600000, 250, 600, 1f, false))
        assertEquals(750L, progressDelay(3600000, 250, 600, 1f, true))
        assertEquals(375L, progressDelay(3600000, 250, 0, 2f, true))
        assertEquals(50L, progressDelay(3600000, 3599950, 600, 1f, false))
    }

    @Test fun noTimerWithoutProgressOrPlayback() {
        assertNull(progressDelay(1000, 0, 0, 1f, false))
        assertNull(progressDelay(1000, 0, 600, 0f, true))
        assertNull(progressDelay(1000, 1000, 600, 1f, true))
    }
}
