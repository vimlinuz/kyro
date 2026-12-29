package io.github.vimlinuz.kyro

import android.content.Intent
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences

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
    val (recent, frequent) = suggestions
    var query by remember { mutableStateOf("") }
    val providers = remember(values) { values.providers() }
    val suggest = Provider.Apps in providers && query.isBlank() && recent.isNotEmpty()
    val results =
        remember(index, query, providers) {
            if (Provider.Apps !in providers) {
                emptyList()
            } else if (suggest) {
                recent + frequent
            } else {
                if (query.isBlank()) apps else index.value.find(query)
            }
        }
    val context = LocalContext.current
    val settings =
        remember(query, providers) {
            if (Provider.Settings in providers && query.trim().length >= 2) destinations.find(query).take(4) else emptyList()
        }
    val allowed = canReadContacts()
    val contacts = contactMatches(active && Provider.Contacts in providers && allowed, query)
    val first =
        providers.firstOrNull {
            when (it) {
                Provider.Apps -> results.isNotEmpty()
                Provider.Settings -> settings.isNotEmpty()
                Provider.Contacts -> contacts.isNotEmpty()
            }
        }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val manager = LocalFocusManager.current
    androidx.compose.runtime.DisposableEffect(active) {
        if (active && focus.requestFocus()) keyboard?.show()
        onDispose {
            if (active) {
                keyboard?.hide()
                manager.clearFocus()
            }
        }
    }
    LaunchedEffect(index, active) {
        if (active && Provider.Apps in providers) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                @Suppress("UNUSED_VARIABLE")
                val warmed = index.value
            }
        }
    }
    val list = rememberLazyListState()
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 12.dp)) {
        TextField(
            query,
            {
                query = it
                list.requestScrollToItem(0)
            },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(focus),
            singleLine = true,
            textStyle = MaterialTheme.typography.titleLarge.copy(color = colors.onBackground),
            colors =
                TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            placeholder = { Text("Search", style = MaterialTheme.typography.titleLarge, color = colors.onSurfaceVariant) },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton({
                        query = ""
                        list.requestScrollToItem(0)
                        focus.requestFocus()
                        keyboard?.show()
                    }) { Icon(Icons.Outlined.Close, "Clear search") }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions =
                KeyboardActions(
                    onGo = {
                        when (first) {
                            Provider.Apps -> launch(results.first())
                            Provider.Settings -> context.openExternal(Intent(settings.first().second))
                            Provider.Contacts -> context.openExternal(Intent(Intent.ACTION_VIEW, contacts.first().second))
                            null -> Unit
                        }
                    },
                ),
        )
        if (first == null) {
            val message =
                when {
                    providers.isEmpty() -> "Enable a provider in Search and history"
                    query.trim().length < 2 && Provider.Apps !in providers -> "Type at least two characters"
                    else -> "No matches"
                }
            Text(message, Modifier.padding(24.dp), color = colors.onSurfaceVariant)
        }
        // Keep the top-anchored rows still while the keyboard slides over them.
        // Resize the viewport once at the destination, not on every IME frame.
        LazyColumn(Modifier.windowInsetsPadding(WindowInsets.imeAnimationTarget).imeNestedScroll(), state = list) {
            if (suggest) {
                listOf("Recent" to recent, "Frequent" to frequent).forEach { (title, entries) ->
                    if (entries.isNotEmpty()) {
                        item(title, contentType = "heading") { SearchHeading(title) }
                        items(entries, key = { it.key }, contentType = { "app" }) {
                            AppRow(it, catalog, launch, menu, Modifier.animateItem(null, resultPlacement, null))
                        }
                    }
                }
                return@LazyColumn
            }
            for (provider in providers) {
                when (provider) {
                    Provider.Apps -> {
                        items(results, key = { it.key }, contentType = { "app" }) { app ->
                            AppRow(app, catalog, launch, menu, Modifier.animateItem(null, resultPlacement, null), query)
                        }
                    }

                    Provider.Settings -> {
                        if (settings.isNotEmpty()) {
                            item("settings", contentType = "heading") { SearchHeading(provider.label) }
                            items(settings, key = { it.second }, contentType = { "setting" }) { (name, action) ->
                                ResultRow(
                                    name,
                                    query,
                                    Modifier.animateItem(null, resultPlacement, null).clickable { context.openExternal(Intent(action)) },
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
                                    query,
                                    Modifier.animateItem(null, resultPlacement, null).clickable {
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
        }
    }
}

private val resultPlacement = spring<IntOffset>(dampingRatio = 1f, stiffness = 850f)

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
