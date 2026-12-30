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

    @Test fun restoringPreferencesCannotEnableNotificationAccess() {
        val prefs =
            preferencesOf(
                stringPreferencesKey(drawerBadge.key) to "Dot",
                stringPreferencesKey(searchBadge.key) to "Count",
                previews.key to true,
                dismissal.key to false,
                conversations.key to true,
            )
        val restored = SettingsBackup.decode(SettingsBackup.encode(prefs).inputStream())
        assertTrue(restored.asMap().isEmpty())
        assertEquals(prefs, SettingsBackup.restore(prefs, restored))
    }

    @Test fun excludeSecretOngoingAndGroupSummaries() {
        assertTrue(eligibleAlert(false, 0, android.app.Notification.VISIBILITY_PRIVATE))
        assertTrue(!eligibleAlert(false, 0, android.app.Notification.VISIBILITY_SECRET))
        assertTrue(!eligibleAlert(true, 0, android.app.Notification.VISIBILITY_PUBLIC))
        assertTrue(!eligibleAlert(false, android.app.Notification.FLAG_GROUP_SUMMARY, android.app.Notification.VISIBILITY_PUBLIC))
    }
}
