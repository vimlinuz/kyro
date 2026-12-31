package io.github.vimlinuz.kyro

import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.provider.DocumentsContract
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.datastore.preferences.core.Preferences

private data class Hit(
    val label: String,
    val run: () -> Unit,
)

@Composable
internal fun PrefixResults(
    prefix: SearchPrefix,
    input: TextFieldState,
    values: Preferences,
    listing: FileListing?,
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

    fun external(
        label: String,
        intent: Intent,
    ) = Hit(label) { context.openExternal(intent) }

    val hits =
        when (prefix) {
            SearchPrefix.Contacts -> {
                if (term.length < 2) {
                    EmptyState("Type at least two characters")
                    return
                }
                val contacts = contactMatches(true, term)
                contacts?.map { (name, uri) ->
                    Hit(name) {
                        if (input.text.toString() == raw) context.openExternal(Intent(Intent.ACTION_VIEW, uri))
                    }
                }
            }

            SearchPrefix.Settings -> {
                destinations.find(term).map { (name, action) -> external(name, Intent(action)) }
            }

            SearchPrefix.Files -> {
                val folder = values[searchFolder]
                if (folder == null || term.length < 2) {
                    EmptyState(
                        if (folder == null) "Choose a folder in Search and history → Search prefixes" else "Type at least two characters",
                    )
                    return
                }
                if (listing == null) {
                    EmptyState("Loading files…")
                    return
                }
                val files = listing.files
                if (files == null) {
                    EmptyState("Folder unavailable. Choose it again in Search and history.")
                    return
                }
                val tree = remember(folder) { folder.toUri() }
                remember(listing, term) { files.matchingFiles(term) }.map {
                    val uri = DocumentsContract.buildDocumentUriUsingTree(tree, it.id)
                    external(
                        it.name,
                        Intent(Intent.ACTION_VIEW).setDataAndType(uri, it.type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                    )
                }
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
        }
    if (hits?.isEmpty() == true) {
        EmptyState("No matches")
        return
    }
    LaunchedEffect(submitted, hits == null) {
        if (hits != null && submitted == raw && input.text.toString() == raw) {
            consume()
            hits.first().run()
        }
    }
    // Contact lookups return at most five rows. Compose them in one pass.
    if (prefix == SearchPrefix.Contacts) {
        val previous = remember { mutableStateOf(emptyList<Hit>()) }
        if (hits != null) SideEffect { previous.value = hits }
        val rows = hits ?: previous.value
        val scroll = rememberScrollState()
        LaunchedEffect(term) { scroll.scrollTo(0) }
        // Leave the rows composed but unplaced while the next lookup is pending.
        val viewport = modifier.layout { measurable, constraints ->
            if (hits == null) {
                layout(constraints.minWidth, constraints.minHeight) {}
            } else {
                val child = measurable.measure(constraints)
                layout(child.width, child.height) { child.place(0, 0) }
            }
        }
        Column(viewport.verticalScroll(scroll)) {
            for (hit in rows) PrefixRow(hit, prefix)
            KeyboardSpacer()
        }
        return
    }
    if (hits == null) return
    // Reset scroll when replacing a long result set with a different query.
    androidx.compose.runtime.key(raw) {
        LazyColumn(modifier) {
            items(hits) { hit -> PrefixRow(hit, prefix) }
            keyboardSpace()
        }
    }
}

@Composable
private fun PrefixRow(
    hit: Hit,
    prefix: SearchPrefix,
) {
    ResultRow(hit.label, Modifier.clickable(onClick = hit.run)) { Text(prefix.symbol.toString(), fontFamily = mono) }
}
