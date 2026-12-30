package io.github.vimlinuz.kyro

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.preferredFrameRate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

@Composable
internal fun Drawer(
    apps: List<App>,
    catalog: AppCatalog,
    alphabet: Alphabet,
    launch: (App) -> Unit,
    menu: AppMenu?,
) {
    val style = LocalOptions.current.badgeStyle(false)
    val counts = notificationCounts(style)
    val groups = remember(apps) { apps.groupBy { it.letter } }
    val offsets = remember(groups) { groups.values.runningFold(0) { sum, group -> sum + group.size + 1 }.dropLast(1) }
    val letters = remember(groups) { groups.keys.toList() }
    val state = rememberLazyListState()
    val current by remember(offsets) { derivedStateOf { offsets.indexOfLast { it <= state.firstVisibleItemIndex } } }
    val view = LocalView.current
    val haptics = remember(view) { GestureHaptics(view) }
    val feedback = LocalOptions.current.hapticsEnabled
    val wave = animateFloatAsState(if (motionEnabled() && alphabet.held) 1f else 0f, kyroSpring(1400f), label = "Alphabet wave")
    LaunchedEffect(offsets, alphabet, feedback) {
        if (offsets.isEmpty()) return@LaunchedEffect
        var lastTick: Int? = null
        // Keep the list still during continuous motion. Release bypasses the dwell time.
        snapshotFlow { alphabet.scrubPosition(offsets.size) to alphabet.held }.collectLatest { (_, held) ->
            val index = alphabet.index(offsets.size)
            if (held && feedback && index != null && index != lastTick) {
                haptics.tick()
            }
            lastTick = index.takeIf { held }
            if (index == null) return@collectLatest
            if (held) delay(72)
            val target = offsets[index]
            if (state.firstVisibleItemIndex != target || state.firstVisibleItemScrollOffset != 0) {
                state.requestScrollToItem(target)
            }
            if (!held && !alphabet.held) alphabet.fraction = null
        }
    }
    Row(Modifier.preferredFrameRate(if (alphabet.held || state.isScrollInProgress) FrameRateCategory.High else FrameRateCategory.Default)) {
        if (alphabet.left && alphabet.side != "Off" && letters.isNotEmpty()) AlphabetRail(letters, alphabet, wave) { current }
        LazyColumn(
            Modifier.weight(1f).graphicsLayer {
                translationX = (if (alphabet.left) 1f else -1f) * wave.value * 20.dp.toPx()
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
                items(entries, key = { it.key }, contentType = { "app" }) {
                    AppRow(it, catalog, launch, menu, style, counts.forApp(it))
                }
            }
        }
        if (!alphabet.left && alphabet.side != "Off" && letters.isNotEmpty()) AlphabetRail(letters, alphabet, wave) { current }
    }
}

@Composable
internal fun AppRow(
    app: App,
    catalog: AppCatalog,
    launch: (App) -> Unit,
    menu: AppMenu?,
    badge: String = "Off",
    count: Int = 0,
) {
    Box {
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
        ResultRow(if (app.work) "${app.name} · Work" else app.name, actions, badge, count) {
            AppIcon(app, catalog)
        }
        if (menu != null && menu.selected == app) AppActions(app, catalog, menu)
    }
}

@Composable
internal fun AppIcon(
    app: App,
    catalog: AppCatalog,
) {
    val themed = LocalOptions.current[adaptive] != false
    val cached = catalog.cachedIcon(app, themed)
    if (BuildConfig.BUILD_TYPE == "benchmark") {
        android.os.Trace.beginSection(if (cached == null) "Kyro.icon.miss" else "Kyro.icon.hit")
        android.os.Trace.endSection()
    }
    val icon =
        cached
            ?: androidx.compose.runtime.key(app, themed) {
                produceState<androidx.compose.ui.graphics.ImageBitmap?>(null) {
                    if (value == null) value = catalog.icon(app, themed)
                }.value
            }
    icon?.let { Image(it, null, Modifier.fillMaxSize()) }
}

@Composable
internal fun ResultRow(
    name: String,
    modifier: Modifier,
    badge: String = "Off",
    count: Int = 0,
    icon: @Composable () -> Unit,
) {
    val options = LocalOptions.current
    val iconSize = (options.choice("icons", "32").toIntOrNull() ?: 32).dp
    val density = LocalDensity.current
    val windowHeight = LocalWindowInfo.current.containerSize.height / density.density
    val labelSize = (options.choice("text", "17").toIntOrNull() ?: 17).sp
    val rowHeight = options.choice("spacing", "Auto").toIntOrNull() ?: ((windowHeight / 56).toInt() * 4).coerceIn(48, 64)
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
            name,
            Modifier.weight(1f, fill = false),
            fontFamily = options.font("font"),
            fontSize = labelSize,
            lineHeight = 1.2.em,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = if (with(density) { labelSize.toDp() } >= 21.dp) 2 else 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        if (count > 0 && badge != "Off") {
            val dot = badge == "Dot"
            Text(
                if (dot) "•" else count.toString(),
                Modifier.semantics { contentDescription = if (dot) "Notifications" else "$count active notifications" },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
