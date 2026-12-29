package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Test

class DiscoveryTest {
    @Test fun settingsFindAliasesAndWordPrefixes() {
        assertEquals("Wi-Fi", destinations.find("wifi").first().first)
        assertEquals("Battery saver", destinations.find("SAV").first().first)
    }

    @Test fun mappingsSurviveUnknownActions() {
        val preferences = preferencesOf(stringPreferencesKey("Left") to "missing", stringPreferencesKey("Up") to "Search")
        assertEquals(Action.Search, preferences.action(Gesture.Left))
        assertEquals(Action.Search, preferences.action(Gesture.Up))
        assertEquals(Action.Settings, preferences.action(Gesture.Hold))
    }
}
