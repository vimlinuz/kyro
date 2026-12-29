package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey

private fun count(key: String) = longPreferencesKey("launches:$key")

private fun last(key: String) = longPreferencesKey("latest:$key")

internal fun MutablePreferences.recordLaunch(
    key: String,
    now: Long,
) {
    this[count(key)] = frequency(key) + 1
    this[last(key)] = now
}

internal fun Preferences.frequency(key: String) = this[count(key)] ?: 0L

internal fun <T> Preferences.suggestions(
    visible: List<T>,
    key: (T) -> String,
): Pair<List<T>, List<T>> {
    val used = visible.filter { frequency(key(it)) > 0 }.sortedByDescending { this[last(key(it))] }
    val recent = used.take(3)
    val frequent =
        used
            .drop(3)
            .filter { frequency(key(it)) >= 2 }
            .sortedByDescending { frequency(key(it)) }
            .take(3)
    return recent to frequent
}

internal fun MutablePreferences.clearUsage() {
    asMap()
        .keys
        .filter { it.name.startsWith("launches:") || it.name.startsWith("latest:") }
        .forEach { remove(longPreferencesKey(it.name)) }
}
