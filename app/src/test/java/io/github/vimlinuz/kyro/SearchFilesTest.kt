package io.github.vimlinuz.kyro

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchFilesTest {
    private val tracks = (1..1048).map { FoundFile("Track $it.mp3", "id-$it", "audio/mpeg") }

    @Test fun editsSearchTheWholeListingEvenAfterHittingTheResultLimit() {
        assertEquals(tracks.take(20), tracks.matchingFiles("track"))
        assertEquals(listOf(tracks.last()), tracks.matchingFiles("TRACK 1048"))
        assertEquals(emptyList<FoundFile>(), tracks.matchingFiles("missing"))
        assertEquals(tracks.take(20), tracks.matchingFiles(".mp3"))
    }

    @Test fun duplicateNamesKeepTheirOwnDocumentIdsAndTypes() {
        val files = listOf(FoundFile("Song", "a", "audio/mpeg"), FoundFile("Song", "b", "audio/flac"))
        assertEquals(files, files.matchingFiles("on"))
    }
}
