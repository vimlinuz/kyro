package io.github.vimlinuz.kyro

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.preferredFrameRate
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
internal fun Drawer(
    apps: List<App>,
    catalog: AppCatalog,
    alphabet: Alphabet,
    launch: (App) -> Unit,
    menu: AppMenu?,
) {
    val groups = remember(apps) { apps.groupBy { it.letter } }
    val offsets = remember(groups) { groups.values.runningFold(0) { sum, group -> sum + group.size + 1 }.dropLast(1) }
    val letters = remember(groups) { groups.keys.toList() }
    val state = rememberLazyListState()
    val current by remember(offsets) { derivedStateOf { offsets.indexOfLast { it <= state.firstVisibleItemIndex } } }
    val view = LocalView.current
    val feedback = LocalOptions.current[vibrate] != false
    val shift = remember { Animatable(0f) }
    val inset by animateFloatAsState(if (alphabet.held) 1f else 0f, spring(stiffness = 1100f), label = "Rail clearance")
    LaunchedEffect(offsets, alphabet, feedback) {
        if (offsets.isEmpty()) return@LaunchedEffect
        snapshotFlow { alphabet.index(offsets.size) to alphabet.held }.collectLatest { (index, held) ->
            if (index == null) return@collectLatest
            if (held && feedback) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            val target = offsets[index]
            if (state.firstVisibleItemIndex != target || state.firstVisibleItemScrollOffset != 0) {
                val direction = if (target > state.firstVisibleItemIndex) 1f else -1f
                state.scrollToItem(target)
                // Limit motion to part of a row even when jumping across the whole alphabet.
                launch {
                    shift.snapTo(direction * 14f)
                    shift.animateTo(0f, spring(dampingRatio = 1f, stiffness = 950f))
                }
            }
            if (!held && !alphabet.held) alphabet.fraction = null
        }
    }
    Row(Modifier.preferredFrameRate(if (alphabet.held || state.isScrollInProgress) FrameRateCategory.High else FrameRateCategory.Default)) {
        if (alphabet.left && alphabet.side != "Off" && letters.isNotEmpty()) AlphabetRail(letters, alphabet) { current }
        LazyColumn(
            Modifier.weight(1f).graphicsLayer {
                translationY = shift.value.dp.toPx()
                translationX = (if (alphabet.left) 1f else -1f) * inset * 20.dp.toPx()
            },
            state = state,
        ) {
            groups.forEach { (letter, entries) ->
                item("header-$letter", contentType = "header") {
                    Text(
                        letter.toString(),
                        Modifier.padding(start = 24.dp, top = 18.dp, bottom = 6.dp),
                        fontFamily = mono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                }
                items(entries, key = { it.key }) { AppRow(it, catalog, launch, menu) }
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
    menu: AppMenu?,
    modifier: Modifier = Modifier,
    query: String = "",
) {
    val themed = LocalOptions.current[adaptive] != false
    val icon = catalog.cachedIcon(app, themed) ?: produceState<ImageBitmap?>(null, app, themed) { value = catalog.icon(app, themed) }.value
    Box(modifier) {
        val actions =
            if (menu == null) {
                Modifier
            } else {
                Modifier.combinedClickable(
                    onLongClickLabel = "App actions",
                    onLongClick = { menu.selected = app },
                    onClick = { launch(app) },
                )
            }
        ResultRow(if (app.work) "${app.name} · Work" else app.name, query, actions) {
            icon?.let { Image(it, null, Modifier.fillMaxSize(), colorFilter = grayscale) }
        }
        if (menu != null && menu.selected == app) AppActions(app, catalog, menu)
    }
}

@Composable
internal fun ResultRow(
    name: String,
    query: String,
    modifier: Modifier,
    icon: @Composable () -> Unit,
) {
    val options = LocalOptions.current
    val iconSize = (options.choice("icons", "32").toIntOrNull() ?: 32).dp
    val windowHeight = LocalWindowInfo.current.containerSize.height / LocalDensity.current.density
    val rowHeight = options.choice("spacing", "Auto").toIntOrNull() ?: ((windowHeight / 56).toInt() * 4).coerceIn(48, 64)
    val color = MaterialTheme.colorScheme.primary
    val label =
        remember(name, query, color) {
            buildAnnotatedString {
                append(name)
                if (query.isNotBlank()) {
                    val emphasis = SpanStyle(fontWeight = FontWeight.Bold, background = color.copy(alpha = 0.17f))
                    for (range in matchRanges(name, query)) addStyle(emphasis, range.first, range.last + 1)
                }
            }
        }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = maxOf(touchTarget, rowHeight.dp, iconSize + 12.dp))
            .padding(horizontal = pageInset),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(iconSize), contentAlignment = Alignment.Center) { icon() }
        Text(
            label,
            fontFamily = options.font("font"),
            fontSize = (options.choice("text", "17").toIntOrNull() ?: 17).sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

private val grayscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
