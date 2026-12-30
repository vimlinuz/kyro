package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.mutablePreferencesOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchPrefixTest {
    @Test fun onlyLeadingEnabledSymbolsChangeScope() {
        val values = mutablePreferencesOf()
        for (text in listOf("", "app", " @", "a@b", "?private")) assertNull(values.prefixFor(text))
        for (prefix in SearchPrefix.entries) {
            assertEquals(prefix.takeUnless { it == SearchPrefix.Web }, values.prefixFor(prefix.symbol.toString()))
            values[prefix.key] = true
            assertEquals(prefix, values.prefixFor("${prefix.symbol} text"))
            values[prefix.key] = false
            assertNull(values.prefixFor("${prefix.symbol} text"))
        }
    }

    @Test fun masterSwitchPreservesPreferencesAndWebConsentIsLocal() {
        val values = mutablePreferencesOf(searchPrefixes to false, SearchPrefix.Web.key to true, SearchPrefix.Tags.key to false)
        assertNull(values.prefixFor("?test"))
        values[searchPrefixes] = true
        assertEquals(SearchPrefix.Web, values.prefixFor("?test"))
        values[searchFolder] = "content://example/tree/private"
        val restored = SettingsBackup.decode(SettingsBackup.encode(values).inputStream())
        assertNull(restored.prefixFor("?test"))
        assertNull(restored[searchFolder])
        assertNull(restored.prefixFor("#work"))
    }

    @Test fun tagsUseSharedAliases() {
        val tags = setOf("work", "#Music")
        assertTrue(tags.matchesTag("Wor"))
        assertTrue(tags.matchesTag("music"))
        assertFalse(tags.matchesTag("ork"))
        assertFalse(emptySet<String>().matchesTag(""))
    }
}
