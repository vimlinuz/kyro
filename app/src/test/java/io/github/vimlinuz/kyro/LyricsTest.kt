package io.github.vimlinuz.kyro

import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsTest {
    @Test fun timestampsFollowSeeksAndPauses() {
        val cues = parseLyrics("[offset:+100]\n[00:02.03][01:00.123]B\n[00:01.5]A\n[00:05]")
        assertEquals("", cues.lineAt(1399))
        assertEquals("A", cues.lineAt(1400))
        assertEquals("B", cues.lineAt(1930))
        assertEquals("", cues.lineAt(5200))
        assertEquals("B", cues.lineAt(60023))
        assertEquals("A", cues.lineAt(1420))
    }

    @Test fun ignoresInvalidLines() {
        assertEquals(emptyList<Cue>(), parseLyrics("[ar:Test]\n[00:75]Invalid\nuntimed"))
    }
}
