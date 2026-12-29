package io.github.vimlinuz.kyro

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences

@Composable
internal fun Search(
    active: Boolean,
    apps: List<App>,
    catalog: AppCatalog,
    values: Preferences,
    launch: (App) -> Unit,
    manage: (App) -> Unit,
) {
    val index =
        remember(apps, values) {
            SearchIndex(apps, frequency = { values.frequency(it.key) }, aliases = { values[aliases(it.key)].orEmpty() }, name = App::name)
        }
    val (recent, frequent) = remember(apps, values) { values.suggestions(apps, App::key) }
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
                index.find(query)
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
    LaunchedEffect(active) {
        if (active) {
            androidx.compose.runtime.withFrameNanos { }
            if (focus.requestFocus()) keyboard?.show()
        } else {
            manager.clearFocus()
            keyboard?.hide()
        }
    }
    Column(Modifier.imePadding().padding(24.dp)) {
        TextField(
            query,
            { query = it },
            Modifier.fillMaxWidth().focusRequester(focus),
            singleLine = true,
            shape = CircleShape,
            colors =
                TextFieldDefaults.colors(
                    focusedContainerColor = Color(0xFF141618),
                    unfocusedContainerColor = Color(0xFF141618),
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            placeholder = { Text("Search") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(Icons.Default.Close, "Clear search") }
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
            Text(message, Modifier.padding(20.dp), color = Color.White)
        }
        LazyColumn(Modifier.padding(top = 12.dp)) {
            if (suggest) {
                listOf("Recent" to recent, "Frequent" to frequent).forEach { (title, entries) ->
                    if (entries.isNotEmpty()) {
                        item(title) { Text(title, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        items(entries, key = { it.key }) { AppRow(it, catalog, launch, manage) }
                    }
                }
                return@LazyColumn
            }
            for (provider in providers) {
                when (provider) {
                    Provider.Apps -> {
                        items(results, key = { it.key }) { app ->
                            val tint =
                                if (first == provider &&
                                    results.first() == app
                                ) {
                                    Color.White.copy(alpha = 0.06f)
                                } else {
                                    Color.Transparent
                                }
                            Column(Modifier.background(tint, RoundedCornerShape(14.dp))) {
                                AppRow(app, catalog, launch, manage)
                            }
                        }
                    }

                    Provider.Settings -> {
                        if (settings.isNotEmpty()) {
                            item { Text("System settings", Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            items(settings) { (name, action) ->
                                Text(
                                    name,
                                    Modifier.fillMaxWidth().clickable { context.openExternal(Intent(action)) }.padding(16.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    Provider.Contacts -> {
                        if (contacts.isNotEmpty()) {
                            item { Text("Contacts", Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            items(contacts) { (name, uri) ->
                                Text(
                                    name,
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable { context.openExternal(Intent(Intent.ACTION_VIEW, uri)) }
                                        .padding(16.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
