package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.mutablePreferencesOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchPrefixTest {
    @Test fun onlyLeadingEnabledSymbolsChangeScope() {
        val values = mutablePreferencesOf()
        for (text in listOf("", "app", " @", "a@b", "?private", ">timer 15m", "#work")) assertNull(values.prefixFor(text))
        for (prefix in SearchPrefix.entries) {
            assertEquals(prefix.takeUnless { it == SearchPrefix.Web }, values.prefixFor(prefix.symbol.toString()))
            values[prefix.key] = true
            assertEquals(prefix, values.prefixFor("${prefix.symbol} text"))
            values[prefix.key] = false
            assertNull(values.prefixFor("${prefix.symbol} text"))
        }
    }

    @Test fun contactPrefixAndRegularSearchAreIndependent() {
        val values = mutablePreferencesOf(searchContacts to false)
        assertEquals(SearchPrefix.Contacts, values.prefixFor("@alex"))
        assertEquals(false, Provider.Contacts in values.providers())
        values[searchContacts] = true
        values[SearchPrefix.Contacts.key] = false
        assertNull(values.prefixFor("@alex"))
        assertEquals(true, Provider.Contacts in values.providers())
    }

    @Test fun settingsPrefixAndRegularSearchAreIndependent() {
        val values = mutablePreferencesOf()
        assertEquals(SearchPrefix.Settings, values.prefixFor(":wifi"))
        assertEquals(false, Provider.Settings in values.providers())
        values[Provider.Settings.key] = true
        values[SearchPrefix.Settings.key] = false
        assertNull(values.prefixFor(":wifi"))
        assertEquals(true, Provider.Settings in values.providers())
    }

    @Test fun masterSwitchPreservesPreferencesAndWebConsentIsLocal() {
        val values = mutablePreferencesOf(searchPrefixes to false, SearchPrefix.Web.key to true, SearchPrefix.Calculator.key to false)
        assertNull(values.prefixFor("?test"))
        values[searchPrefixes] = true
        assertEquals(SearchPrefix.Web, values.prefixFor("?test"))
        values[searchFolder] = "content://example/tree/private"
        val restored = SettingsBackup.decode(SettingsBackup.encode(values).inputStream())
        assertNull(restored.prefixFor("?test"))
        assertNull(restored[searchFolder])
        assertNull(restored.prefixFor("=1+2"))
    }

    @Test fun legacyBackupSkipsRemovedPrefixesAndRestoresOtherOptions() {
        // Export from the previous format with prefixActions, prefixTags and searchPrefixes disabled.
        val backup =
            java.util.Base64.getDecoder().decode(
                "AA9LeXJvIHNldHRpbmdzIDEAAAAyAAAAADLA78kAAAADAA1wcmVmaXhBY3Rpb25zAAAKcHJlZml4VGFncwAADnNlYXJjaFByZWZpeGVzAA==",
            )
        val restored = SettingsBackup.decode(backup.inputStream())
        assertEquals(false, restored[searchPrefixes])
        assertEquals(1, restored.asMap().size)
    }

    @Test fun scopePickerHonorsSwitchesAndPreservesTheQuery() {
        val values = mutablePreferencesOf(SearchPrefix.Files.key to false)
        assertEquals(listOf(SearchPrefix.Contacts, SearchPrefix.Calculator, SearchPrefix.Settings), values.availableScopes())
        assertEquals("@/alex", values.changeScope("/alex", SearchPrefix.Contacts))
        assertEquals(":alex", values.changeScope("@alex", SearchPrefix.Settings))
        assertEquals("alex", values.changeScope(":alex", null))
        assertEquals("=", values.changeScope("", SearchPrefix.Calculator))
        values[searchPrefixes] = false
        assertEquals(emptyList<SearchPrefix>(), values.availableScopes())
    }
}
