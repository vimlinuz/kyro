package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Test

class ProviderTest {
    @Test
    fun respectsOrderAndRequiresContactsOptIn() {
        val values = mutablePreferencesOf()
        assertEquals(listOf(Provider.Apps, Provider.Settings), values.providers())
        values[stringPreferencesKey("providerOrder")] = "Contacts,Settings,Apps"
        assertEquals(listOf(Provider.Settings, Provider.Apps), values.providers())
        values[Provider.Apps.key] = false
        values[Provider.Contacts.key] = true
        assertEquals(listOf(Provider.Contacts, Provider.Settings), values.providers())
    }
}
