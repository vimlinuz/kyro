package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class SettingsBackupTest {
    private val size = stringPreferencesKey("clockSize")
    private val alias = aliases("UserHandle{0}/sample/activity")
    private val source =
        preferencesOf(
            size to "92",
            twentyFour to false,
            alias to setOf("電話", "a,b"),
            hiddenApps to setOf("hidden"),
            widgetOrder to "2:100",
            introduced to true,
        )

    @Test fun restoresIndependentHomeAndWidgetVisibility() {
        val keys = listOf(homeProgress, homeTimes, widgetEditButton, widgetClock, widgetDate, widgetMusic, widgetProgress, widgetTimes)
        val prefs = preferencesOf(*keys.map { it to false }.toTypedArray())
        val decoded = SettingsBackup.decode(SettingsBackup.encode(prefs).inputStream())
        keys.forEach { assertEquals(false, decoded[it]) }
    }

    @Test fun widgetClockFollowsHomeUntilOverridden() {
        val home = preferencesOf(twentyFour to false, stringPreferencesKey("date") to "Hidden")
        assertEquals(false, home.widgetUses24Hours())
        assertEquals("Hidden", home.widgetDatePattern())
        val custom =
            home.toMutablePreferences().apply {
                this[stringPreferencesKey("widgetTime")] = "24-hour"
                this[stringPreferencesKey("widgetDateFormat")] = "MMM d · EEE"
                this[stringPreferencesKey("widgetClockFont")] = "Imported"
            }
        val decoded = SettingsBackup.decode(SettingsBackup.encode(custom).inputStream())
        assertEquals(true, decoded.widgetUses24Hours())
        assertEquals("MMM d · EEE", decoded.widgetDatePattern())
        assertEquals(false, decoded[twentyFour])
        assertEquals("Hidden", decoded[stringPreferencesKey("date")])
        assertNull(decoded[stringPreferencesKey("widgetClockFont")])
    }

    @Test fun chargingSizeDefaultsToOriginalAndRestoresWithinBounds() {
        val key = stringPreferencesKey(chargingSize.key)
        assertEquals(1f, preferencesOf().chargingScale())
        for (percent in listOf(50, 100, 150)) {
            val data = SettingsBackup.encode(preferencesOf(key to percent.toString()))
            assertEquals(percent / 100f, SettingsBackup.decode(data.inputStream()).chargingScale())
        }
        assertEquals(1.5f, preferencesOf(key to "200").chargingScale())
        assertEquals(0.5f, preferencesOf(key to "0").chargingScale())
    }

    @Test fun chargingAnimationDefaultsOffAndRestoresEveryStyle() {
        assertEquals("Off", chargingAnimation.default)
        val key = stringPreferencesKey(chargingAnimation.key)
        chargingAnimation.options.forEach { style ->
            val data = SettingsBackup.encode(preferencesOf(key to style))
            assertEquals(style, SettingsBackup.decode(data.inputStream())[key])
        }
        val unknown = SettingsBackup.encode(preferencesOf(key to "Unknown"))
        assertThrows(Exception::class.java) { SettingsBackup.decode(unknown.inputStream()) }
    }

    @Test fun restoresPortableValuesAndPreservesDeviceState() {
        val decoded = SettingsBackup.decode(SettingsBackup.encode(source).inputStream())
        assertNull(decoded[widgetOrder])
        assertNull(decoded[introduced])
        val current = preferencesOf(widgetOrder to "1:120", showAlarm to false, widgetsPaused to true).toMutablePreferences()
        current[alias] = setOf("local")
        current[hiddenApps] = setOf("private")
        current.recordLaunch("app", 123L)
        val restored = SettingsBackup.restore(current, decoded)
        assertEquals(false, restored[twentyFour])
        assertEquals("92", restored[size])
        assertNull(decoded[alias])
        assertNull(decoded[hiddenApps])
        assertEquals(setOf("local"), restored[alias])
        assertEquals(setOf("private"), restored[hiddenApps])
        val bytes = SettingsBackup.encode(source).decodeToString()
        org.junit.Assert.assertFalse("sample/activity" in bytes || "hidden" in bytes || "電話" in bytes)
        assertEquals("1:120", restored[widgetOrder])
        assertEquals(true, restored[widgetsPaused])
        assertEquals(1L, restored.frequency("app"))
        assertNull(restored[showAlarm])
    }

    @Test fun rejectsDamagedFilesAndInvalidSettings() {
        val data = SettingsBackup.encode(source)
        for (invalid in listOf(
            data.copyOf(8),
            data + 1,
            data.copyOf().apply { this[lastIndex]++ },
            SettingsBackup.encode(preferencesOf(size to "1000")),
        )) {
            assertThrows(Exception::class.java) { SettingsBackup.decode(invalid.inputStream()) }
        }
    }

    @Test fun linkedClockUsesLiveHomeValuesWithoutOverwritingWidgetChoices() {
        val prefs =
            preferencesOf(
                linkClock.key to true,
                homeClock to false,
                widgetClock to true,
                homeAlarm to true,
                showAlarm to false,
                size to "102",
                stringPreferencesKey("widgetClockSize") to "35",
                stringPreferencesKey("widgetTime") to "12-hour",
                stringPreferencesKey("alignment") to "End",
                stringPreferencesKey("widgetDateFormat") to "EEEE",
            )
        val restored = SettingsBackup.decode(SettingsBackup.encode(prefs).inputStream()).toMutablePreferences()
        assertEquals(prefs, restored)
        assertEquals(102, restored.clockSize(true))
        restored[size] = "72"
        assertEquals(72, restored.clockSize(true))
        assertEquals("End", restored.clockAlignment(true))
        assertEquals(true, restored.stackedClock(true))
        assertEquals(true, restored.widgetUses24Hours())
        assertEquals("EEEE · dd MMM", restored.widgetDatePattern())
        restored[linkClock.key] = false
        assertEquals(35, restored.clockSize(true))
        assertEquals("Center", restored.clockAlignment(true))
        assertEquals(false, restored.stackedClock(true))
        assertEquals(false, restored.widgetUses24Hours())
        assertEquals("EEEE", restored.widgetDatePattern())
    }

    @Test fun legacyHiddenDatesKeepTheirVisibilityAfterUpgradeOrRestore() {
        val old = preferencesOf(stringPreferencesKey("date") to "Hidden")
        val upgraded = DateVisibilityMigration.splitVisibility(old)
        assertEquals(false, upgraded[homeDate])
        assertEquals(false, upgraded[widgetDate])
        assertNull(upgraded[stringPreferencesKey("date")])
        val custom = old.toMutablePreferences().apply { this[stringPreferencesKey("widgetDateFormat")] = "EEE" }
        val restored = SettingsBackup.restore(source, SettingsBackup.decode(SettingsBackup.encode(custom).inputStream()))
        assertEquals(false, restored[homeDate])
        assertNull(restored[widgetDate])
        assertEquals("EEE", restored.widgetDatePattern())
    }
}
