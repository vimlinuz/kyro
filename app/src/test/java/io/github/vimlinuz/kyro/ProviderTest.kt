package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Test

class ProviderTest {
    @Test
    fun respectsOrderAndRequiresContactsOptIn() {
        val values = mutablePreferencesOf()
        assertEquals(listOf(Provider.Apps), values.providers())
        values[Provider.Settings.key] = true
        values[stringPreferencesKey("providerOrder")] = "Contacts,Settings,Apps"
        assertEquals(listOf(Provider.Settings, Provider.Apps), values.providers())
        values[Provider.Apps.key] = false
        values[Provider.Contacts.key] = true
        assertEquals(listOf(Provider.Contacts, Provider.Settings), values.providers())
    }

    @Test fun actionsAreOptInAndOlderOrdersStillRestore() {
        val order = stringPreferencesKey("providerOrder")
        val values = mutablePreferencesOf(order to "Settings,Contacts,Apps", Provider.Settings.key to true)

        fun restore() = SettingsBackup.decode(SettingsBackup.encode(values).inputStream()).providers()
        assertEquals(listOf(Provider.Settings, Provider.Apps), restore())
        values[Provider.Shortcuts.key] = true
        assertEquals(Provider.Shortcuts, values.providers().last())
        assertEquals(false, Provider.Shortcuts in restore())
        values[order] = "Shortcuts,Apps,Contacts,Settings"
        assertEquals(Provider.Shortcuts, values.providers().first())
    }
}
