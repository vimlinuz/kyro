package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationSettingsTest {
    @Test fun notificationsStayOffUntilEnabled() {
        val options = emptyPreferences()
        assertEquals("Off", options.badgeStyle(false))
        assertEquals("Off", options.badgeStyle(true))
        val controls = settingsIndex(31).getValue(Section.Notifications)
        assertTrue(controls.filterIsInstance<Toggle>().all { !it.default })
        assertTrue(conversations in controls)
        assertTrue(conversations !in settingsIndex(30).getValue(Section.Notifications))
    }

    @Test fun badgeSurfacesAndMenuPermissionsRestoreIndependently() {
        val prefs =
            preferencesOf(
                stringPreferencesKey(drawerBadge.key) to "Dot",
                stringPreferencesKey(searchBadge.key) to "Count",
                previews.key to true,
                dismissal.key to false,
                conversations.key to true,
            )
        val restored = SettingsBackup.decode(SettingsBackup.encode(prefs).inputStream())
        assertEquals("Dot", restored.badgeStyle(false))
        assertEquals("Count", restored.badgeStyle(true))
        assertEquals(true, restored[previews.key])
        assertEquals(true, restored[conversations.key])
        assertEquals(false, restored[dismissal.key])
        assertEquals(null, restored[notificationActions.key])
    }
}
