package io.github.vimlinuz.kyro

import android.media.session.PlaybackState
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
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
            assertTrue(options.visible && options.hide)
            assertEquals(MusicAction.Open, options.tap)
            assertEquals(MusicAction.Switch, options.hold)
            assertEquals(MusicAction.Next, options.left)
            assertEquals(MusicAction.Previous, options.right)
            assertFalse(options.bar || options.times || options.tint)
        }
    }

    @Test fun presetsPreserveBehaviorAndOtherPage() {
        prefs[widgetTimes] = true
        prefs[home.legacyTap] = false
        for (preset in MusicPreset.entries) {
            home.applyPreset(prefs, preset)
            val options = home.read(prefs)
            assertEquals(preset, options.preset)
            assertEquals(MusicAction.Off, options.tap)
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
        prefs[widgets.legacySwipe] = false
        prefs[home.enabled.key] = false
        prefs[widgets.tint.key] = true
        val restored = SettingsBackup.decode(SettingsBackup.encode(prefs).inputStream())
        assertEquals(prefs, restored)
        assertEquals(MusicPreset.Minimal, home.read(restored).preset)
        assertEquals(MusicPreset.Detailed, widgets.read(restored).preset)
    }

    @Test fun gesturesOverrideLegacySwitchesIndependently() {
        prefs[home.legacySwipe] = false
        assertEquals(MusicAction.Off, home.read(prefs).left)
        prefs[stringPreferencesKey(home.left.key)] = MusicAction.Next.label
        prefs[stringPreferencesKey(home.tap.key)] = MusicAction.Toggle.label
        prefs[stringPreferencesKey(widgets.hold.key)] = MusicAction.Off.label
        home.applyPreset(prefs, MusicPreset.Standard)
        val restored = SettingsBackup.decode(SettingsBackup.encode(prefs).inputStream())
        assertEquals(MusicAction.Next, home.read(restored).left)
        assertEquals(MusicAction.Off, home.read(restored).right)
        assertEquals(MusicAction.Toggle, home.read(restored).tap)
        assertEquals(MusicAction.Open, widgets.read(restored).tap)
        assertEquals(MusicAction.Off, widgets.read(restored).hold)
        home.reset(prefs)
        assertEquals(MusicAction.Previous, home.read(prefs).right)
        assertEquals(MusicAction.Open, home.read(prefs).tap)
        assertEquals(MusicAction.Off, widgets.read(prefs).hold)
    }

    @Test fun gesturesRespectSessionCapabilities() {
        assertFalse(MusicAction.Switch.supported(0L, false, 1))
        assertTrue(MusicAction.Switch.supported(0L, true, 2))
        assertFalse(MusicAction.Next.supported(PlaybackState.ACTION_SKIP_TO_PREVIOUS, false, 1))
        assertTrue(MusicAction.Toggle.supported(PlaybackState.ACTION_PLAY, false, 1))
        assertFalse(MusicAction.Toggle.supported(PlaybackState.ACTION_PLAY, true, 1))
        assertTrue(MusicAction.Toggle.supported(PlaybackState.ACTION_PLAY_PAUSE, true, 1))
        assertFalse(MusicAction.Off.supported(-1L, true, 2))
    }

    @Test fun emptyLayoutHasNoContent() {
        val options = home.read(prefs)
        assertFalse(options.copy(enabled = false).visible)
        val empty = options.copy(image = "None", title = false, artist = false, skip = false, play = false)
        assertFalse(empty.visible)
        assertTrue(empty.copy(times = true).visible)
    }

    @Test fun linkingPreservesVisibilityAndRestoresOverridesAcrossBackup() {
        widgets.applyPreset(prefs, MusicPreset.Detailed)
        prefs[home.enabled.key] = false
        prefs[widgets.hide.key] = false
        prefs[linkMusic.key] = true
        home.applyPreset(prefs, MusicPreset.Minimal)
        prefs[stringPreferencesKey(home.left.key)] = MusicAction.Toggle.label
        val restored = SettingsBackup.decode(SettingsBackup.encode(prefs).inputStream()).toMutablePreferences()
        assertEquals(home.read(restored).copy(enabled = true, hide = false), widgets.read(restored))
        restored[linkMusic.key] = false
        assertEquals(MusicPreset.Detailed, widgets.read(restored).preset)
        assertEquals(MusicAction.Next, widgets.read(restored).left)
    }

    @Test fun visualizerRespectsLinkingPlacementAndReset() {
        assertFalse(home.read(prefs).visual.enabled)
        prefs[stringPreferencesKey(home.visual.style.key)] = "Circular"
        prefs[stringPreferencesKey(home.visual.height.key)] = "40"
        assertEquals(VisualPosition.Ring, home.read(prefs).visual.position)
        assertFalse(widgets.read(prefs).visual.enabled)
        prefs[stringPreferencesKey(home.image.key)] = "None"
        assertEquals(VisualPosition.Above, home.read(prefs).visual.position)
        prefs[linkMusic.key] = true
        prefs[home.bar.key] = true
        prefs[stringPreferencesKey(home.visual.placement.key)] = "Replace seek bar"
        val copy = SettingsBackup.decode(SettingsBackup.encode(prefs).inputStream())
        assertEquals(40, widgets.read(copy).visual.height)
        assertFalse(widgets.read(copy).seek)
        assertTrue(widgets.read(copy).bar)
        home.reset(prefs)
        assertEquals(mutablePreferencesOf(linkMusic.key to true), prefs)
    }

    @Test fun musicOverviewHidesInactiveDetailsAndRevealsOneGroup() {
        for (page in MusicPage.entries) {
            val simple = page.overview(page.read(prefs), false)
            assertTrue(simple.size <= 7)
            assertEquals(listOf(page.visual.style), simple.groupFor(page.visual.style)?.children)
            prefs[stringPreferencesKey(page.visual.style.key)] = "Dots"
            val full = page.overview(page.read(prefs), false)
            val groups = full.filterIsInstance<SettingGroup>()
            val all = full.expandedRows(groups.map { it.title })
            assertEquals(all.size, all.distinctBy { it.title }.size)
            assertTrue(all.containsAll(page.settings + pauseTimeout))
            val remaining = full.expandedRows(groups.drop(1).map { it.title })
            assertEquals(all - groups.first().children.toSet(), remaining)
            for (target in page.settings + pauseTimeout) {
                val visible = full.expandedRows(listOfNotNull(full.groupFor(target)?.title))
                assertTrue(target in visible)
                assertEquals(visible.size, visible.distinctBy { it.title }.size)
            }
        }
        val linked = widgets.overview(widgets.read(prefs), true)
        assertTrue(linkMusic in linked)
        assertNull(linked.groupFor(widgets.visual.style))
        assertTrue(pauseTimeout in linked.expandedRows(listOfNotNull(linked.groupFor(widgets.hide)?.title)))
    }
}
