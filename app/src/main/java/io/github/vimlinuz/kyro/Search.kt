package io.github.vimlinuz.kyro

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

@Composable
internal fun Search(
    apps: List<App>,
    catalog: AppCatalog,
    launch: (App) -> Unit,
    manage: (App) -> Unit,
) {
    val index = remember(apps) { SearchIndex(apps, App::name) }
    var query by remember { mutableStateOf("") }
    val results = remember(index, query) { index.find(query) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(Modifier.padding(24.dp)) {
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
            placeholder = { Text("Search apps") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(Icons.Default.Close, "Clear search") }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { results.firstOrNull()?.let(launch) }),
        )
        if (results.isEmpty()) Text("No matching apps", Modifier.padding(20.dp), color = Color.White)
        LazyColumn(Modifier.padding(top = 12.dp)) {
            items(results, key = { it.key }) { app ->
                val tint = if (results.first() == app) Color.White.copy(alpha = 0.06f) else Color.Transparent
                Column(Modifier.background(tint, RoundedCornerShape(14.dp))) {
                    AppRow(app, catalog, launch, manage)
                }
            }
        }
    }
}
