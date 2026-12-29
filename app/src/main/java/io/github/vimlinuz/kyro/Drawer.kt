package io.github.vimlinuz.kyro

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
internal fun Drawer(
    apps: List<App>,
    catalog: AppCatalog,
    launch: (App) -> Unit,
) {
    val groups = remember(apps) { apps.groupBy { it.letter } }
    val offsets = remember(groups) { groups.values.runningFold(0) { sum, group -> sum + group.size + 1 }.dropLast(1) }
    val letters = remember(groups) { groups.keys.toList() }
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val current by remember(offsets) { derivedStateOf { offsets.indexOfLast { it <= state.firstVisibleItemIndex } } }
    Row {
        LazyColumn(Modifier.weight(1f), state = state) {
            groups.forEach { (letter, entries) ->
                item("header-$letter") {
                    Text(
                        letter.toString(),
                        Modifier.padding(start = 28.dp, top = 20.dp, bottom = 8.dp),
                        fontFamily = mono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                }
                items(entries, key = { it.key }) { AppRow(it, catalog, launch) }
            }
        }
        if (letters.isNotEmpty()) {
            var touched by remember(letters) { mutableIntStateOf(-1) }
            Column(
                Modifier.width(48.dp).fillMaxHeight().pointerInput(letters, offsets) {
                    awaitEachGesture {
                        var pointer = awaitFirstDown()
                        try {
                            while (pointer.pressed) {
                                val index = (pointer.position.y * letters.size / size.height).toInt().coerceIn(letters.indices)
                                if (touched != index) {
                                    scope.launch { state.scrollToItem(offsets[index]) }
                                    touched = index
                                }
                                pointer.consume()
                                pointer = awaitPointerEvent().changes.firstOrNull { it.id == pointer.id } ?: break
                            }
                        } finally {
                            touched = -1
                        }
                    }
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                letters.forEachIndexed { index, letter ->
                    val selected = index == if (touched >= 0) touched else current
                    val emphasis by animateFloatAsState(if (selected) 1f else 0f, tween(100), label = "Selected letter")
                    val distance = abs(index - touched)
                    val wave by animateFloatAsState(
                        if (touched < 0) 0f else (1f - distance / 3f).coerceAtLeast(0f),
                        tween(100),
                        label = "Alphabet wave",
                    )
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            letter.toString(),
                            Modifier.graphicsLayer {
                                translationX = -20.dp.toPx() * wave * wave
                                scaleX = 1f + 0.5f * emphasis + 0.3f * wave
                                scaleY = scaleX
                            },
                            fontFamily = mono,
                            fontSize = 11.sp,
                            lineHeight = 12.sp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppRow(
    app: App,
    catalog: AppCatalog,
    launch: (App) -> Unit,
) {
    val icon by produceState<ImageBitmap?>(null, app) { value = catalog.icon(app) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { launch(app) }
            .heightIn(min = 56.dp)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(32.dp)) {
            icon?.let { Image(it, null, colorFilter = grayscale) }
        }
        Text(app.name, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
    }
}

private val grayscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
