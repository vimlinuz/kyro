package io.github.vimlinuz.kyro

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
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

internal fun List<Setting>.expandedRows(open: List<String>) =
    buildList {
        for (row in this@expandedRows) {
            add(row)
            if (row is SettingGroup && row.title in open) addAll(row.children)
        }
    }

internal class SettingRows(
    val items: List<Setting>,
    val list: LazyListState,
    val expanded: List<String>,
    val toggle: (SettingGroup) -> Unit,
)

@Composable
internal fun rememberSettingRows(
    overview: List<Setting>,
    target: Setting?,
    offset: Int = 0,
): SettingRows {
    var open by rememberSaveable { mutableStateOf(listOfNotNull(overview.groupFor(target)?.title)) }
    val items = overview.expandedRows(open)
    val index = items.indexOf(target)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = if (index > 0) index + offset else 0)
    return SettingRows(items, list, open) { group ->
        open = if (group.title in open) open - group.title else open + group.title
    }
}

internal fun LazyListScope.settingItems(
    rows: SettingRows,
    content: @Composable (Setting) -> Unit,
) {
    items(rows.items, key = { it.title }, contentType = { it.javaClass }) { setting ->
        // Give neighboring rows a head start so their labels clear the new controls.
        Column(Modifier.animateItem(fadeInSpec = tween(110, delayMillis = 60), placementSpec = kyroSpring(), fadeOutSpec = tween(70))) {
            content(setting)
        }
    }
}

@Composable
internal fun GroupHeader(
    group: SettingGroup,
    rows: SettingRows,
) {
    GroupHeader(group.title, group.summary, group.title in rows.expanded) { rows.toggle(group) }
}

@Composable
internal fun GroupHeader(
    title: String,
    summary: String,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val requester = remember { BringIntoViewRequester() }
    var reveal by remember { mutableStateOf(false) }
    val revealHeight = with(LocalDensity.current) { (64.dp + touchTarget * 2).toPx() }
    // Only a tap should scroll. Restoring a tab or following a search result already sets the position.
    if (expanded && reveal) {
        LaunchedEffect(requester) {
            withFrameNanos { }
            requester.bringIntoView(Rect(0f, 0f, 1f, revealHeight))
            reveal = false
        }
    }
    val angle = animateFloatAsState(if (expanded) 180f else 0f, kyroSpring(), label = "Settings group")
    Row(
        Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(requester)
            .clickable(role = Role.Button) {
                reveal = !expanded
                onClick()
            }.semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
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
