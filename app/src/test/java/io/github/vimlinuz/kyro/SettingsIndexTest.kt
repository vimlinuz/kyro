package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsIndexTest {
    private val index = settingsIndex(33)

    @Test fun findsSectionsAndIndividualSettings() {
        assertEquals(Section.entries.toList(), index.findSettings("  ").map { it.section })
        assertEquals(Section.Manage, index.findSettings("aliases").single().section)
        assertEquals(Section.Setup, index.findSettings("accessibility").single().section)
        val results = index.findSettings(" SIZE  clock ")
        assertEquals(listOf(false, true), results.map { it.widgets })
        assertTrue(results.all { it.section == Section.Clock })
        val sizes = results.map { ((if (it.widgets) it.section.widgetSettings() else index.getValue(it.section))[it.index] as Scale).key }
        assertTrue(index.findSettings("widgets music swipe left").single().widgets)
        assertEquals(Section.Clock, index.findSettings("widget clock size").single().section)
        assertEquals(listOf("clockSize", "widgetClockSize"), sizes)
        val charging = index.findSettings("charging size").single()
        assertEquals(chargingSize, index.getValue(charging.section)[charging.index])
        assertTrue(index.findSettings("nonexistent").isEmpty())
    }

    @Test fun hapticsRequireOptInAndRespectSavedChoices() {
        val values = mutablePreferencesOf()
        assertFalse(values.hapticsEnabled)
        values[hapticFeedback.key] = true
        assertTrue(values.hapticsEnabled)
        values[hapticFeedback.key] = false
        assertFalse(values.hapticsEnabled)
    }

    @Test fun respectsPlatformAndGestureDefaults() {
        val older = settingsIndex(29)
        assertTrue(older.findSettings("themed icon").isEmpty())
        assertTrue(older.findSettings("accent").isEmpty())
        val up = older.getValue(Section.Gestures).filterIsInstance<Pick>().first { it.key == "Up" }
        assertEquals("Recents", up.default)
        assertTrue("Lock" in up.options)
    }

    @Test fun everyControlHasAUniqueRowAndValidDefault() {
        (index.values + listOf(widgetClockSettings, MusicPage.Widgets.settings)).forEach { rows ->
            assertEquals(rows.size, rows.map { it.title }.distinct().size)
            rows.filterIsInstance<Scale>().forEach { assertTrue(it.default in it.range) }
            rows.filterIsInstance<Pick>().forEach { assertTrue(it.default in it.options) }
        }
    }

    @Test fun clockSearchRevealsEachControlWithoutChangingLinkedVisibility() {
        for (widgets in listOf(false, true)) {
            val overview = clockOverview(widgets, false)
            val settings = if (widgets) widgetClockSettings else homeClockSettings
            for (target in settings) {
                assertTrue(target in overview.expandedRows(listOfNotNull(overview.groupFor(target)?.title)))
            }
        }
        assertEquals(widgetClockVisibility, clockOverview(true, true))
    }

    @Test fun hiddenDetailsPointSearchToTheirParentControl() {
        val values = mutablePreferencesOf(stringPreferencesKey(railSide.key) to "Off")
        assertEquals(railSide, railHeight.prerequisite(values))
        assertEquals(chargingAnimation, chargingSize.prerequisite(values))
        assertEquals(previews, dismissal.prerequisite(values))
        assertEquals(previews, notificationActions.prerequisite(values))
        values[previews.key] = true
        values[stringPreferencesKey(chargingAnimation.key)] = "Bolt"
        values[stringPreferencesKey(railSide.key)] = "Both"
        assertTrue(listOf(railHeight, chargingSize, dismissal, notificationActions).all { it.prerequisite(values) == null })
    }
}
