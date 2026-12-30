package io.github.vimlinuz.kyro

import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.provider.AlarmClock
import android.provider.MediaStore
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class Hit(
    val label: String,
    val app: App? = null,
    val run: () -> Unit,
)

@Composable
internal fun PrefixResults(
    prefix: SearchPrefix,
    input: TextFieldState,
    values: Preferences,
    apps: List<App>,
    catalog: AppCatalog,
    launch: (App) -> Unit,
    menu: AppMenu,
    modifier: Modifier,
    submitted: String?,
    consume: () -> Unit,
) {
    val context = LocalContext.current
    val raw = input.text.toString()
    val term = raw.drop(1).trim()
    LaunchedEffect(raw, submitted) {
        if (submitted != null && submitted != raw) consume()
    }
    val required = prefix.provider
    if (required != null && required !in values.providers()) {
        EmptyState("Enable ${required.label} in Search and history")
        return
    }

    fun external(
        label: String,
        intent: Intent,
    ) = Hit(label) { context.openExternal(intent) }

    val hits =
        when (prefix) {
            SearchPrefix.Contacts -> {
                if (!canReadContacts()) {
                    EmptyState("Allow contact access in Search and history")
                    return
                }
                if (term.length < 2) {
                    EmptyState("Type at least two characters")
                    return
                }
                contactMatches(true, term)?.map { (name, uri) -> external(name, Intent(Intent.ACTION_VIEW, uri)) } ?: return
            }

            SearchPrefix.Settings -> {
                destinations.find(term).map { (name, action) -> external(name, Intent(action)) }
            }

            SearchPrefix.Tags -> {
                var tagged by remember(term, apps, values) { mutableStateOf<List<App>?>(null) }
                LaunchedEffect(term, apps, values) {
                    tagged = withContext(Dispatchers.Default) { apps.filter { values[aliases(it.key)].orEmpty().matchesTag(term) } }
                }
                tagged?.map { app -> Hit(app.name, app) { launch(app) } } ?: return
            }

            SearchPrefix.Files -> {
                val folder = values[searchFolder]
                if (folder == null || term.length < 2) {
                    EmptyState(
                        if (folder == null) "Choose a folder in Search and history → Search prefixes" else "Type at least two characters",
                    )
                    return
                }
                var files by remember(folder, term) { mutableStateOf<List<FoundFile>?>(null) }
                var failed by remember(folder, term) { mutableStateOf(false) }
                LaunchedEffect(folder, term) {
                    delay(180)
                    files = context.findFiles(folder, term)
                    failed = files == null
                }
                if (failed) EmptyState("Folder unavailable. Choose it again in Search and history.")
                files?.map {
                    external(
                        it.name,
                        Intent(Intent.ACTION_VIEW).setDataAndType(it.uri, it.type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                    )
                } ?: return
            }

            SearchPrefix.Calculator -> {
                val answer = calculate(term)
                if (answer == null) {
                    EmptyState("Enter a calculation, like 1250 × 12%")
                    return
                }
                listOf(
                    Hit("$answer · Copy") {
                        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Result", answer))
                    },
                )
            }

            SearchPrefix.Web -> {
                if (term.isEmpty()) {
                    EmptyState("Type a query and press Go to open your search app")
                    return
                }
                listOf(external("Search the web for “$term”", Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, term)))
            }

            SearchPrefix.Actions -> {
                val hit =
                    when (val command = quickAction(term)) {
                        QuickAction.Camera -> {
                            external("Open camera", Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
                        }

                        is QuickAction.Timer -> {
                            external("Set $term", Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, command.seconds))
                        }

                        is QuickAction.Alarm -> {
                            external(
                                "Set $term",
                                Intent(AlarmClock.ACTION_SET_ALARM)
                                    .putExtra(AlarmClock.EXTRA_HOUR, command.hour)
                                    .putExtra(AlarmClock.EXTRA_MINUTES, command.minute),
                            )
                        }

                        null -> {
                            EmptyState("Try timer 15m, alarm 6:30 or camera")
                            return
                        }
                    }
                listOf(hit)
            }
        }
    if (hits.isEmpty()) {
        EmptyState(if (prefix == SearchPrefix.Tags) "No matching tags. Add aliases in Manage apps." else "No matches")
        return
    }
    LaunchedEffect(submitted) {
        if (submitted == raw && input.text.toString() == raw) {
            consume()
            hits.first().run()
        }
    }
    // Reset scroll when replacing a long result set with a different query.
    androidx.compose.runtime.key(raw) {
        LazyColumn(modifier) {
            items(hits) { hit ->
                if (hit.app != null) {
                    AppRow(hit.app, catalog, launch, menu, "Off", 0)
                } else {
                    ResultRow(hit.label, Modifier.clickable { hit.run() }) { Text(prefix.symbol.toString(), fontFamily = mono) }
                }
            }
        }
    }
}
