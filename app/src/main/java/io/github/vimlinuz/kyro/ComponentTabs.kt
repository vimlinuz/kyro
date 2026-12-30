package io.github.vimlinuz.kyro

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Composable
internal fun ComponentTabs(
    startOnWidgets: Boolean,
    content: @Composable (widgets: Boolean) -> Unit,
) {
    var page by rememberSaveable { mutableStateOf(startOnWidgets) }
    val state = rememberSaveableStateHolder()
    Row(Modifier.selectableGroup().padding(horizontal = pageInset), verticalAlignment = Alignment.CenterVertically) {
        listOf(false, true).forEach { tab ->
            val labelColor by animateColorAsState(
                if (page == tab) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                kyroSpring(),
                label = "Component tab color",
            )
            Text(
                if (tab) "Widgets" else "Home",
                Modifier
                    .weight(1f)
                    .selectable(page == tab, role = Role.Tab) {
                        page = tab
                    }.heightIn(min = touchTarget)
                    .padding(vertical = 12.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
                color = labelColor,
            )
        }
    }
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val sign = if (targetState) direction else -direction
            (slideInHorizontally(kyroSpring()) { sign * it / 8 } + fadeIn(kyroSpring())) togetherWith
                (slideOutHorizontally(kyroSpring()) { -sign * it / 8 } + fadeOut(kyroSpring()))
        },
        label = "Component settings page",
    ) { current ->
        state.SaveableStateProvider(current) { content(current) }
    }
}
