package io.github.vimlinuz.kyro

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchIndexTest {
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
}
