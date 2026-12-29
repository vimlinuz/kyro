package io.github.vimlinuz.kyro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlphabetTest {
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
