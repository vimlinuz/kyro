package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.mutablePreferencesOf
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageTest {
    @Test
    fun clearHistoryPreservesPreferences() {
        val values = mutablePreferencesOf()
        values[hiddenApps] = setOf("A")
        values.recordLaunch("A", 42)
        values.clearUsage()
        assertEquals(setOf(hiddenApps), values.asMap().keys)
    }

    @Test
    fun suggestionsExcludeHiddenAppsAndAvoidDuplicates() {
        val values = mutablePreferencesOf()
        val apps = listOf("A", "B", "C", "D", "E", "F")
        assertEquals(emptyList<String>() to emptyList<String>(), values.suggestions(apps) { it })
        listOf("A", "B", "B", "A", "B", "C", "D", "E", "F", "hidden").forEachIndexed { i, key ->
            values.recordLaunch(key, i.toLong())
        }
        assertEquals(listOf("F", "E", "D") to listOf("B", "A"), values.suggestions(apps) { it })
    }

    @Test
    fun frequencyBreaksTiesOnlyWithinMatchTier() {
        val names = listOf("Go", "Goal", "Gone", "My Go")
        val index = SearchIndex(names, frequency = { names.indexOf(it).toLong() }) { it }
        assertEquals(listOf("Go", "Gone", "Goal", "My Go"), index.find("go"))
    }
}
