package io.github.vimlinuz.kyro

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSettingsTest {
    private val installed = ApplicationInfo.FLAG_INSTALLED

    @Test fun requiresAnEnabledConfigurationActivity() {
        assertTrue(widgetAppAvailable(true, installed) { true })
        assertFalse(widgetAppAvailable(true, installed) { false })
    }

    @Test fun unavailableAppsSkipTheActivityLookup() {
        val unexpected = { error("Unavailable app should not be queried") }
        assertFalse(widgetAppAvailable(false, installed, unexpected))
        assertFalse(widgetAppAvailable(true, 0, unexpected))
        assertFalse(widgetAppAvailable(true, installed or ApplicationInfo.FLAG_SUSPENDED, unexpected))
    }
}
