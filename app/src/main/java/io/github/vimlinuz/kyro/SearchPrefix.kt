package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey

internal val searchPrefixes = booleanPreferencesKey("searchPrefixes")

internal enum class SearchPrefix(
    val symbol: Char,
    val label: String,
) {
    Contacts('@', "Contacts"),
    Files('/', "Files"),
    Calculator('=', "Calculator"),
    Settings(':', "System settings"),
    Web('?', "Web search"),
    ;

    val key = booleanPreferencesKey("prefix$name")

    fun enabled(values: Preferences) = values[key] ?: (this != Web)
}

internal fun Preferences.prefixFor(input: CharSequence): SearchPrefix? {
    if (this[searchPrefixes] == false || input.isEmpty()) return null
    return SearchPrefix.entries.firstOrNull { it.symbol == input[0] && it.enabled(this) }
}
