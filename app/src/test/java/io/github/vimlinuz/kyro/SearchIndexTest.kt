package io.github.vimlinuz.kyro

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchIndexTest {
    @Test
    fun repeatedQueriesKeepFrequencyTiesStableAndBlankInputAlphabetical() {
        val apps = listOf("Map", "Map A", "Map B", "Map C", "My Map")
        val search = SearchIndex(apps, frequency = { if (it == "Map C" || it == "My Map") 8L else 0L }) { it }
        repeat(2) {
            assertEquals(listOf("Map", "Map C", "Map A", "Map B", "My Map"), search.find("map"))
            assertEquals(apps, search.find(""))
        }
    }

    @Test
    fun aliasPrefixesFollowWordMatchesAndBeatPartialMatches() {
        val names = listOf("Player", "Music", "My Mix", "Remix", "Mix")
        val index = SearchIndex(names, aliases = { if (it == "Player") setOf("MIXER", "songs") else emptySet() }) { it }
        assertEquals(listOf("Mix", "My Mix", "Player", "Remix"), index.find("Mix"))
        assertEquals(listOf("Player"), index.find("SONGS"))
    }

    @Test
    fun toleratesOneEditButPreservesExactMatches() {
        val apps = SearchIndex(listOf("Spotify", "Spotfiy", "My Notes")) { it }
        assertEquals(listOf("Spotfiy", "Spotify"), apps.find("spotfiy"))
        for (term in listOf("spotfy", "spottify", "spotidy")) assertEquals("Spotify", apps.find(term).first())
        assertEquals(listOf("My Notes"), apps.find("noets"))
        assertEquals(emptyList<String>(), apps.find("notsz"))
    }

    private val names = listOf("AFire", "Docs", "Folio", "Fi", "Files", "Firefox", "Google Fit")
    private val index = SearchIndex(names) { it }

    @Test
    fun ranksExactPrefixWordPartialAndSubsequence() {
        assertEquals(listOf("Fi", "Files", "Firefox", "Google Fit", "AFire", "Folio"), index.find(" FI "))
    }

    @Test
    fun keepsOriginalOrderAndHandlesMissingMatches() {
        assertEquals(names, index.find("  "))
        assertEquals(emptyList<String>(), index.find("zzz"))
        assertEquals(listOf("Firefox"), index.find("frfx"))
    }

    @Test
    fun highlightsVisibleMatchesOnly() {
        assertEquals(listOf(7..10), matchRanges("Google Maps", " MAPS "))
        assertEquals(listOf(0..0, 7..7), matchRanges("Google Maps", "gm"))
        assertEquals(emptyList<IntRange>(), matchRanges("Google Maps", "directions"))
        assertEquals(emptyList<IntRange>(), matchRanges("Google Maps", "  "))
    }
}
