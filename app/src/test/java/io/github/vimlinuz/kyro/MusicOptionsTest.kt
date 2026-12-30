package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.mutablePreferencesOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicOptionsTest {
    private val home = MusicPage.Home
    private val widgets = MusicPage.Widgets
    private val prefs = mutablePreferencesOf()

    @Test fun compactIsIdleByDefault() {
        for (page in MusicPage.entries) {
            val options = page.read(prefs)
            assertEquals(MusicPreset.Compact, options.preset)
            assertTrue(options.visible && options.hide && options.tap && options.swipe)
            assertFalse(options.bar || options.times || options.tint)
        }
    }

    @Test fun presetsPreserveBehaviorAndOtherPage() {
        prefs[widgetTimes] = true
        prefs[home.tap.key] = false
        for (preset in MusicPreset.entries) {
            home.applyPreset(prefs, preset)
            val options = home.read(prefs)
            assertEquals(preset, options.preset)
            assertFalse(options.tap)
            assertTrue(widgets.read(prefs).times)
        }
        prefs[home.artist.key] = false
        assertNull(home.read(prefs).preset)
        home.reset(prefs)
        assertEquals(mutablePreferencesOf(widgetTimes to true), prefs)
    }

    @Test fun backupKeepsBothConfigurations() {
        home.applyPreset(prefs, MusicPreset.Minimal)
        widgets.applyPreset(prefs, MusicPreset.Detailed)
        prefs[widgets.swipe.key] = false
        prefs[home.enabled.key] = false
        prefs[widgets.tint.key] = true
        val restored = SettingsBackup.decode(SettingsBackup.encode(prefs).inputStream())
        assertEquals(prefs, restored)
        assertEquals(MusicPreset.Minimal, home.read(restored).preset)
        assertEquals(MusicPreset.Detailed, widgets.read(restored).preset)
    }

    @Test fun emptyLayoutHasNoContent() {
        val options = home.read(prefs)
        assertFalse(options.copy(enabled = false).visible)
        val empty = options.copy(image = "None", title = false, artist = false, skip = false, play = false)
        assertFalse(empty.visible)
        assertTrue(empty.copy(times = true).visible)
    }
}
