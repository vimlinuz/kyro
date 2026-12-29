package io.github.vimlinuz.kyro

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.preferredFrameRate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

@Composable
internal fun Drawer(
    apps: List<App>,
    catalog: AppCatalog,
    alphabet: Alphabet,
    launch: (App) -> Unit,
    manage: (App) -> Unit,
) {
    val groups = remember(apps) { apps.groupBy { it.letter } }
    val offsets = remember(groups) { groups.values.runningFold(0) { sum, group -> sum + group.size + 1 }.dropLast(1) }
    val letters = remember(groups) { groups.keys.toList() }
    val state = rememberLazyListState()
    val current by remember(offsets) { derivedStateOf { offsets.indexOfLast { it <= state.firstVisibleItemIndex } } }
    val view = LocalView.current
    val feedback = LocalOptions.current[vibrate] != false
    LaunchedEffect(offsets, alphabet, feedback) {
        if (offsets.isEmpty()) return@LaunchedEffect
        snapshotFlow { alphabet.index(offsets.size) to alphabet.held }.collectLatest { (index, held) ->
            if (index == null) return@collectLatest
            // The rail draws every pointer sample. Skip intermediate list layouts during a flick.
            if (held) delay(36)
            if (held && feedback) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            val target = offsets[index]
            if (state.firstVisibleItemIndex != target || state.firstVisibleItemScrollOffset != 0) {
                state.requestScrollToItem(target)
            }
            if (!held && !alphabet.held) {
                alphabet.fraction = null
            }
        }
    }
    Row(Modifier.preferredFrameRate(if (alphabet.held || state.isScrollInProgress) FrameRateCategory.High else FrameRateCategory.Default)) {
        if (alphabet.left && alphabet.side != "Off" && letters.isNotEmpty()) AlphabetRail(letters, alphabet) { current }
        LazyColumn(Modifier.weight(1f), state = state) {
            groups.forEach { (letter, entries) ->
                item("header-$letter", contentType = "header") {
                    Text(
                        letter.toString(),
                        Modifier.padding(start = 28.dp, top = 20.dp, bottom = 8.dp),
                        fontFamily = mono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                }
                items(entries, key = { it.key }) { AppRow(it, catalog, launch, manage) }
            }
        }
        if (!alphabet.left && alphabet.side != "Off" && letters.isNotEmpty()) AlphabetRail(letters, alphabet) { current }
    }
}

@Composable
internal fun AppRow(
    app: App,
    catalog: AppCatalog,
    launch: (App) -> Unit,
    manage: (App) -> Unit,
) {
    val options = LocalOptions.current
    val iconSize = (options.choice("icons", "32").toIntOrNull() ?: 32).dp
    val themed = options[adaptive] != false
    val icon = catalog.cachedIcon(app, themed) ?: produceState<ImageBitmap?>(null, app, themed) { value = catalog.icon(app, themed) }.value
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onLongClickLabel = "App actions", onLongClick = { manage(app) }, onClick = { launch(app) })
            .heightIn(min = (options.choice("spacing", "56").toIntOrNull() ?: 56).dp)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(iconSize)) {
            icon?.let { Image(it, null, colorFilter = grayscale) }
        }
        Text(
            if (app.work) "${app.name} · Work" else app.name,
            fontFamily = options.font("font"),
            fontSize = (options.choice("text", "17").toIntOrNull() ?: 17).sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private val grayscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
