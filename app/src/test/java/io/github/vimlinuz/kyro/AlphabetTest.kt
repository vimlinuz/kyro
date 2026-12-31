package io.github.vimlinuz.kyro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlphabetTest {
    @Test fun jumpOffsetsAndWarmupFollowDisplayedOrder() {
        val sections = DrawerSections(listOf("Alpha", "Beta", "Arc", "Zoom")) { it.first() }
        assertEquals(listOf("Alpha", "Arc", "Beta"), sections.firstApps(3))
        assertEquals("ABZ".toList(), sections.letters)
        assertEquals(listOf(0, 3, 5), sections.offsets)
        val rail = Alphabet()
        rail.track(100f, 100)
        rail.held = false
        assertEquals(5, sections.offsets[requireNotNull(rail.index(sections.letters.size))])
        rail.fraction = null
        assertNull(rail.index(sections.letters.size))
    }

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

    @Test fun fullScreenTouchesMatchTheInsetDrawerRail() {
        val rail = Alphabet(heightPercent = 70)
        // The 20 letters occupy 1588 px starting at y = 420 on the A32.
        for (index in 0 until 20) {
            val y = 420f + (index + 0.7f) * 1588 / 20
            rail.track(y, 2400, insetTop = 80, insetBottom = 52)
            assertEquals(index, rail.index(20))
        }
    }

    @Test fun halfHeightDoublesTravelOnEitherEdge() {
        for (side in listOf("Left", "Right", "Both")) {
            val short = Alphabet(side, 50)
            val full = Alphabet(side)
            short.track(500f, 1000)
            assertEquals(10, short.index(20))
            short.track(600f, 1000)
            full.track(600f, 1000)
            assertEquals(14, short.index(20))
            assertEquals(12, full.index(20))
        }
    }

    @Test fun shorterRailClampsOutsideAndMatchesRoundedLetterCenters() {
        val rail = Alphabet(heightPercent = 60)
        rail.track(0f, 1003)
        assertEquals(0f, rail.last)
        // Canvas is 602px tall, centered at a rounded top of 201px.
        repeat(26) { index ->
            rail.track(201f + (index + 0.5f) * 602 / 26, 1003)
            assertEquals(index, rail.index(26))
        }
        rail.track(1003f, 1003)
        assertEquals(1f, rail.last)
        assertEquals(25, rail.index(26))
    }

    @Test fun clampsInvalidHeightPreferences() {
        assertEquals(0.5f, Alphabet(heightPercent = -1).heightFraction)
        assertEquals(1f, Alphabet(heightPercent = 110).heightFraction)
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
