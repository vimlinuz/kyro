package io.github.vimlinuz.kyro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicSwipeTest {
    @Test fun feedbackFollowsTheSwipeWithBoundedTravel() {
        assertEquals(-0.5f, musicPull(Gesture.Left, -20f, 20f))
        assertEquals(0.5f, musicPull(Gesture.Right, 40f, 40f))
        assertTrue(musicPull(Gesture.Right, 4000f, 20f) in 0.5f..1f)
        assertTrue(musicPull(Gesture.Left, -4000f, 20f) in -1f..-0.5f)
    }

    @Test fun reversingReturnsToCenterWithoutSuggestingAnOppositeAction() {
        assertEquals(0f, musicPull(Gesture.Left, 15f, 20f))
        assertEquals(0f, musicPull(Gesture.Right, -15f, 20f))
        assertEquals(0f, musicPull(Gesture.Right, 0f, 20f))
    }
}
