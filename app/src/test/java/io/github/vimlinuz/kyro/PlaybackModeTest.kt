package io.github.vimlinuz.kyro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackModeTest {
    @Test fun recognizesModeCommandsByIdentifierOrLabel() {
        assertEquals("Shuffle", playbackMode("player.TOGGLE_SHUFFLE", "Mix"))
        assertEquals("Repeat", playbackMode("mode2", "Repeat one"))
        assertNull(playbackMode("player.FAVORITE", "Like"))
    }
}
