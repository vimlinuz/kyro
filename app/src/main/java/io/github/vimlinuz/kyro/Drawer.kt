package io.github.vimlinuz.kyro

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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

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
            Column(
                Modifier.width(48.dp).fillMaxHeight().pointerInput(letters, offsets) {
                    awaitEachGesture {
                        var pointer = awaitFirstDown()
                        var last = -1
                        while (pointer.pressed) {
                            val index = (pointer.position.y * letters.size / size.height).toInt().coerceIn(letters.indices)
                            if (last != index) {
                                scope.launch { state.scrollToItem(offsets[index]) }
                                last = index
                            }
                            pointer.consume()
                            pointer = awaitPointerEvent().changes.first()
                        }
                    }
                },
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                letters.forEachIndexed { index, letter ->
                    Text(
                        letter.toString(),
                        fontFamily = mono,
                        fontSize = if (index == current) 18.sp else 11.sp,
                        color = if (index == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
