package io.github.vimlinuz.kyro

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

// Groups exist only in the UI. The search index and backups keep the original controls.
internal class SettingGroup(
    title: String,
    val summary: String,
    val children: List<Setting>,
) : Setting(title)

internal fun List<Setting>.groupFor(target: Setting?) = filterIsInstance<SettingGroup>().firstOrNull { target in it.children }

internal fun List<Setting>.expandedRows(open: String?) =
    buildList {
        for (row in this@expandedRows) {
            add(row)
            if (row is SettingGroup && row.title == open) addAll(row.children)
        }
    }

internal class SettingRows(
    val items: List<Setting>,
    val list: LazyListState,
    val expanded: String?,
    val toggle: (SettingGroup) -> Unit,
)

@Composable
internal fun rememberSettingRows(
    overview: List<Setting>,
    target: Setting?,
    offset: Int = 0,
): SettingRows {
    var open by rememberSaveable { mutableStateOf(overview.groupFor(target)?.title) }
    val items = overview.expandedRows(open)
    val index = items.indexOf(target)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = if (index > 0) index + offset else 0)
    return SettingRows(items, list, open) { group ->
        open = group.title.takeUnless { it == open }
        // Closing another group can remove many rows above the tapped header.
        if (open != null) list.requestScrollToItem(overview.indexOf(group) + offset)
    }
}

@Composable
internal fun GroupHeader(
    group: SettingGroup,
    rows: SettingRows,
) {
    GroupHeader(group.title, group.summary, group.title == rows.expanded) { rows.toggle(group) }
}

@Composable
internal fun GroupHeader(
    title: String,
    summary: String,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val angle = animateFloatAsState(if (expanded) 180f else 0f, kyroSpring(), label = "Settings group")
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
            .heightIn(min = 64.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Outlined.KeyboardArrowDown, null, Modifier.graphicsLayer { rotationZ = angle.value })
    }
}
