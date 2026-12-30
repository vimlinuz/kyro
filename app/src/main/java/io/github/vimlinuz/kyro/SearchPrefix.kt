package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey

internal val searchPrefixes = booleanPreferencesKey("searchPrefixes")

internal enum class SearchPrefix(
    val symbol: Char,
    val label: String,
    val provider: Provider? = null,
) {
    Contacts('@', "Contacts", Provider.Contacts),
    Tags('#', "Tags", Provider.Apps),
    Files('/', "Files"),
    Actions('>', "Quick actions"),
    Calculator('=', "Calculator"),
    Settings(':', "System settings", Provider.Settings),
    Web('?', "Web search"),
    ;

    val key = booleanPreferencesKey("prefix$name")

    fun enabled(values: Preferences) = values[key] ?: (this != Web)
}

internal fun Preferences.prefixFor(input: CharSequence): SearchPrefix? {
    if (this[searchPrefixes] == false || input.isEmpty()) return null
    return SearchPrefix.entries.firstOrNull { it.symbol == input[0] && it.enabled(this) }
}

internal fun Set<String>.matchesTag(term: String) = any { it.removePrefix("#").startsWith(term, ignoreCase = true) }
