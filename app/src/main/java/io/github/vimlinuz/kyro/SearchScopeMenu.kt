package io.github.vimlinuz.kyro

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences

@Composable
internal fun SearchScopeMenu(
    values: Preferences,
    current: SearchPrefix?,
    select: (SearchPrefix?) -> Unit,
) {
    val scopes = remember(values) { values.availableScopes() }
    var open by remember(scopes) { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { open = true },
            enabled = scopes.isNotEmpty(),
            modifier =
                Modifier.semantics {
                    if (scopes.isNotEmpty()) contentDescription = "Choose search mode, ${current?.label ?: "Regular search"}"
                },
        ) {
            Crossfade(current, animationSpec = tween(120), label = "Search mode") { ScopeIcon(it) }
        }
        DropdownMenu(open, { open = false }, shape = RoundedCornerShape(20.dp), shadowElevation = 0.dp) {
            for (scope in listOf(null) + scopes) {
                DropdownMenuItem(
                    text = { Text(scope?.label ?: "Regular search") },
                    leadingIcon = { ScopeIcon(scope) },
                    trailingIcon = { if (scope != null) Text(scope.symbol.toString()) },
                    onClick = {
                        open = false
                        if (current != scope) select(scope)
                    },
                )
            }
        }
    }
}

@Composable
private fun ScopeIcon(scope: SearchPrefix?) {
    val size = Modifier.size(20.dp)
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    when (scope) {
        null -> Icon(Icons.Outlined.Search, null, size, tint)
        SearchPrefix.Contacts -> Icon(Icons.Outlined.Person, null, size, tint)
        SearchPrefix.Settings -> Icon(Icons.Outlined.Settings, null, size, tint)
        SearchPrefix.Files -> Icon(painterResource(R.drawable.search_folder), null, size, tint)
        SearchPrefix.Calculator -> Icon(painterResource(R.drawable.search_calculator), null, size, tint)
        SearchPrefix.Web -> Icon(painterResource(R.drawable.search_globe), null, size, tint)
    }
}
