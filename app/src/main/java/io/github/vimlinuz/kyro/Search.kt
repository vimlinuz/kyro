package io.github.vimlinuz.kyro

import android.content.Intent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imeAnimationSource
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private data class Matches(
    val query: String,
    val apps: List<App>,
    val settings: List<Pair<String, String>>,
    val actions: List<AppAction> = emptyList(),
    val actionsReady: Boolean = false,
    val edit: Int = 0,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Search(
    active: Boolean,
    apps: List<App>,
    catalog: AppCatalog,
    values: Preferences,
    launch: (App) -> Unit,
    menu: AppMenu,
    index: Lazy<SearchIndex<App>>,
    suggestions: Pair<List<App>, List<App>>,
) {
    val trace = if (BuildConfig.BUILD_TYPE == "benchmark") remember { SearchTrace() } else null
    val input = remember { TextFieldState() }
    var submitted by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    val manager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focused = remember { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(active) {
        if (active) focus.requestFocus()
        onDispose {
            if (active && focused.value) {
                keyboard?.hide()
                manager.clearFocus()
            }
        }
    }
    val prefix by remember(input, values) {
        androidx.compose.runtime.derivedStateOf { values.prefixFor(input.text) }
    }
    val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value == Lifecycle.State.RESUMED
    val listing = if (active) rememberFileListing(values[searchFolder], resumed && prefix == SearchPrefix.Files) else null
    val viewport = Modifier.imeNestedScroll()
    Column(Modifier.padding(top = 12.dp)) {
        SearchField(input, trace, focus, focused, prefix, values) { if (active) submitted = input.text.toString() }
        val scope = prefix
        if (scope != null) {
            // Keep the permission launcher registered while Android pauses Kyro for the dialog.
            if (active && scope == SearchPrefix.Contacts && !canReadContacts()) {
                LaunchedEffect(submitted) { submitted = null }
                EmptyState("Allow contact access to search by name with @.")
                ContactAccessButton()
                return@Column
            }
            if (!active || !resumed) LaunchedEffect(submitted) { submitted = null }
            if (active) {
                PrefixResults(scope, input, values, listing, viewport, submitted.takeIf { resumed }) { submitted = null }
            }
            return@Column
        }
        val (recent, frequent) = suggestions
        val providers = remember(values) { values.providers() }
        val showApps = Provider.Apps in providers
        val enabled = active && Provider.Shortcuts in providers
        var actionIndex by remember(enabled, apps) { mutableStateOf<SearchIndex<AppAction>?>(null) }
        LaunchedEffect(enabled, apps, catalog, resumed) {
            if (enabled && resumed) actionIndex = catalog.actionIndex(apps)
        }
        val initial =
            remember(index, providers, suggestions) {
                Matches(
                    "",
                    if (!showApps) {
                        emptyList()
                    } else if (recent.isEmpty()) {
                        apps
                    } else {
                        recent + frequent
                    },
                    emptyList(),
                )
            }
        var matches by remember(initial, index, providers) { mutableStateOf(initial) }
        val list = rememberLazyListState()
        LaunchedEffect(index, providers, initial, actionIndex, enabled, values) {
            snapshotFlow { input.text.toString() }.collectLatest { term ->
                if (values.prefixFor(term) != null) return@collectLatest
                if (submitted != term) submitted = null
                val edit = trace?.currentEdit() ?: 0
                val next =
                    if (term.isBlank()) {
                        initial.copy(query = term, edit = edit)
                    } else {
                        withContext(Dispatchers.Default) {
                            if (trace != null) android.os.Trace.beginSection("Kyro.search.rank.$edit")
                            try {
                                Matches(
                                    term,
                                    if (showApps) index.value.find(term) else emptyList(),
                                    if (Provider.Settings in providers &&
                                        term.trim().length >= 2
                                    ) {
                                        destinations.find(term).take(4)
                                    } else {
                                        emptyList()
                                    },
                                    if (term.trim().length >= 2) actionIndex?.find(term).orEmpty().take(6) else emptyList(),
                                    actionIndex != null,
                                    edit,
                                )
                            } finally {
                                if (trace != null) android.os.Trace.endSection()
                            }
                        }
                    }
                if (input.text.toString() == term) {
                    // A stable item key can otherwise anchor the old first app below a new top match.
                    if (matches.query != term &&
                        (list.canScrollBackward || list.isScrollInProgress || matches.apps.firstOrNull() != next.apps.firstOrNull())
                    ) {
                        list.requestScrollToItem(0)
                    }
                    trace?.mark("publish", edit)
                    matches = next
                }
            }
        }
        val (query, results, settings, actions) = matches
        if (trace != null) {
            val id = matches.edit
            androidx.compose.runtime.SideEffect { trace.mark("compose", id) }
        }
        val badge = if (active && showApps) values.badgeStyle(true) else "Off"
        val counts = notificationCounts(badge)
        val suggest = showApps && query.isBlank() && recent.isNotEmpty()
        val context = LocalContext.current
        val allowed = active && Provider.Contacts in providers && canReadContacts()
        val contactResults = contactMatches(allowed, query)
        val contacts = contactResults.orEmpty()
        val first =
            providers.firstOrNull {
                when (it) {
                    Provider.Shortcuts -> enabled && actions.isNotEmpty()
                    Provider.Apps -> results.isNotEmpty()
                    Provider.Settings -> settings.isNotEmpty()
                    Provider.Contacts -> contacts.isNotEmpty()
                }
            }
        LaunchedEffect(index, active, showApps) {
            if (active && showApps) {
                withContext(Dispatchers.Default) {
                    @Suppress("UNUSED_VARIABLE")
                    val warmed = index.value
                }
            }
        }
        // Go can arrive before ranking finishes. Only launch from the submitted query.
        LaunchedEffect(submitted, matches, active, resumed, first, actionIndex, contactResults) {
            val term = submitted ?: return@LaunchedEffect
            if (!active || !resumed || input.text.toString() != term) {
                submitted = null
                return@LaunchedEffect
            }
            if (term != query) return@LaunchedEffect
            val firstPosition = first?.let(providers::indexOf) ?: providers.size
            if (contactResults == null && providers.indexOf(Provider.Contacts) < firstPosition) return@LaunchedEffect
            if (enabled && term.trim().length >= 2 && !matches.actionsReady && providers.indexOf(Provider.Shortcuts) < firstPosition) {
                return@LaunchedEffect
            }
            submitted = null
            when (first) {
                Provider.Shortcuts -> actions.first().let { menu.launch(it.app, it.shortcut) }
                Provider.Apps -> launch(results.first())
                Provider.Settings -> context.openExternal(Intent(settings.first().second))
                Provider.Contacts -> context.openExternal(Intent(Intent.ACTION_VIEW, contacts.first().second))
                null -> Unit
            }
        }
        val colors = MaterialTheme.colorScheme
        if (first == null && contactResults != null && active) {
            val message =
                when {
                    providers.isEmpty() -> "Enable a provider in Search and history"
                    query.trim().length < 2 && Provider.Apps !in providers -> "Type at least two characters"
                    Provider.Contacts in providers && !allowed -> "Allow contact access in Search and history to include contacts"
                    else -> "No matches"
                }
            EmptyState(message)
        }
        // Keep the top-anchored rows still while the keyboard slides over them.
        val resultsViewport = trace?.results(viewport, matches.edit) ?: viewport
        if (suggest) {
            // Recent and Frequent have at most three apps each. Compose them in one pass.
            Column(resultsViewport.verticalScroll(rememberScrollState())) {
                listOf("Recent" to recent, "Frequent" to frequent).forEach { (title, entries) ->
                    if (entries.isNotEmpty()) {
                        SearchHeading(title)
                        for (app in entries) {
                            androidx.compose.runtime.key(app.key) {
                                AppRow(app, catalog, launch, menu, badge, counts.forApp(app))
                            }
                        }
                    }
                }
                KeyboardSpacer()
            }
            return@Column
        }
        LazyColumn(resultsViewport, state = list) {
            for (provider in providers) {
                when (provider) {
                    Provider.Apps -> {
                        items(results, key = { it.key }, contentType = { "app" }) { app ->
                            AppRow(app, catalog, launch, menu, badge, counts.forApp(app))
                        }
                    }

                    Provider.Shortcuts -> {
                        if (enabled && actions.isNotEmpty()) {
                            item("actions", contentType = "heading") { SearchHeading(provider.label) }
                            items(
                                actions,
                                key = { "action:${it.app.key}:${it.shortcut.id}" },
                                contentType = { "action" },
                            ) { (app, shortcut) ->
                                val owner = if (app.work) "${app.name} · Work" else app.name
                                ResultRow("${shortcut.shortLabel} · $owner", Modifier.clickable { menu.launch(app, shortcut) }) {
                                    AppIcon(app, catalog)
                                }
                            }
                        }
                    }

                    Provider.Settings -> {
                        if (settings.isNotEmpty()) {
                            item("settings", contentType = "heading") { SearchHeading(provider.label) }
                            items(settings, key = { it.second }, contentType = { "setting" }) { (name, action) ->
                                ResultRow(
                                    name,
                                    Modifier.clickable { context.openExternal(Intent(action)) },
                                ) {
                                    Icon(Icons.Outlined.Settings, null, tint = colors.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    Provider.Contacts -> {
                        if (contacts.isNotEmpty()) {
                            item("contacts", contentType = "heading") { SearchHeading(provider.label) }
                            items(contacts, key = { it.second.toString() }, contentType = { "contact" }) { (name, uri) ->
                                ResultRow(
                                    name,
                                    Modifier.clickable {
                                        context.openExternal(Intent(Intent.ACTION_VIEW, uri))
                                    },
                                ) {
                                    Icon(Icons.Outlined.Person, null, tint = colors.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            keyboardSpace()
        }
    }
}

// Reserve scroll range only at the tail. Keep the viewport stable during IME motion.
@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.keyboardSpace() {
    item(contentType = "ime") { KeyboardSpacer() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KeyboardSpacer() {
    val keyboard = WindowInsets.imeAnimationSource.union(WindowInsets.imeAnimationTarget)
    val density = LocalDensity.current
    var heldBottom by remember { mutableIntStateOf(0) }
    // A chooser can hide the keyboard and clamp a scrolled list to a shorter range.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        heldBottom = keyboard.getBottom(density)
    }
    val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value == Lifecycle.State.RESUMED
    if (resumed && heldBottom > 0) {
        LaunchedEffect(density) {
            // Bound the wait in case Android returns without reopening the keyboard.
            withTimeoutOrNull(500) { snapshotFlow { keyboard.getBottom(density) }.first { it > 0 } }
            heldBottom = 0
        }
    }
    Spacer(Modifier.windowInsetsBottomHeight(keyboard.union(WindowInsets(bottom = heldBottom))))
}

@Composable
private fun SearchHeading(title: String) {
    Text(
        title,
        Modifier.padding(start = 24.dp, top = 20.dp, bottom = 6.dp).semantics { heading() },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 13.sp,
        fontFamily = mono,
    )
}

@Composable
private fun SearchField(
    input: TextFieldState,
    trace: SearchTrace?,
    focus: FocusRequester,
    focused: androidx.compose.runtime.MutableState<Boolean>,
    prefix: SearchPrefix?,
    values: Preferences,
    onGo: () -> Unit,
) {
    val empty by remember(input) { androidx.compose.runtime.derivedStateOf { input.text.isEmpty() } }
    val keyboard = LocalSoftwareKeyboardController.current
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .background(colors.surfaceContainerHigh, CircleShape)
            .heightIn(min = touchTarget),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchScopeMenu(values, prefix) { target ->
            input.setTextAndPlaceCursorAtEnd(values.changeScope(input.text.toString(), target))
            focus.requestFocus()
            keyboard?.show()
        }
        val style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 20.sp)
        BasicTextField(
            input,
            Modifier
                .weight(1f)
                .focusRequester(focus)
                .onFocusChanged { focused.value = it.isFocused }
                .semantics { contentDescription = "Search" },
            inputTransformation = trace,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = style.copy(color = colors.onBackground),
            cursorBrush = SolidColor(colors.primary),
            decorator = { field ->
                Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                    if (empty) Text("Search…", style = style, color = colors.onSurfaceVariant, maxLines = 1)
                    field()
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            onKeyboardAction = { onGo() },
        )
        Box(Modifier.size(touchTarget), contentAlignment = Alignment.Center) {
            androidx.compose.animation.AnimatedVisibility(!empty, enter = fadeIn(tween(120)), exit = fadeOut(tween(90))) {
                IconButton({
                    input.clearText()
                    focus.requestFocus()
                    keyboard?.show()
                }) { Icon(Icons.Outlined.Close, "Clear search", Modifier.size(20.dp)) }
            }
        }
    }
}
