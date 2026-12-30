package io.github.vimlinuz.kyro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlphabetTest {
    @Test fun pressSelectsImmediatelyAndDraggingPastEdgesStaysInBounds() {
        val rail = Alphabet()
        rail.track(50f, 100)
        assertEquals(true, rail.held)
        assertEquals(5, rail.index(10))
        rail.track(-5f, 100)
        assertEquals(0f, rail.last)
        rail.track(105f, 100)
        assertEquals(1f, rail.last)
    }

    @Test fun ignoresTremorsButDetectsMovementInsideALetter() {
        val rail = Alphabet()
        rail.fraction = 0.501f
        val position = rail.scrubPosition(10)
        rail.fraction = 0.502f
        assertEquals(position, rail.scrubPosition(10))
        rail.fraction = 0.55f
        assertEquals(5, rail.index(10))
        org.junit.Assert.assertNotEquals(position, rail.scrubPosition(10))
    }

    @Test
    fun mapsEdgesAndMiddleToAvailableGroups() {
        val alphabet = Alphabet()
        assertNull(alphabet.index(10))
        alphabet.fraction = 0f
        assertNull(alphabet.index(0))
        assertEquals(0, alphabet.index(10))
        alphabet.fraction = 0.5f
        assertEquals(5, alphabet.index(10))
        alphabet.fraction = 1f
        assertEquals(9, alphabet.index(10))
    }
}
