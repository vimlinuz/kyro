package io.github.vimlinuz.kyro

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WidgetPicker(
    controller: WidgetController,
    dismiss: () -> Unit,
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    val providers by produceState<List<WidgetOption>?>(null) {
        value =
            withContext(Dispatchers.IO) {
                runCatching {
                    controller.manager.installedProviders
                        .filter { it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 }
                        .filter {
                            it.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER == 0
                        }.mapNotNull { info ->
                            runCatching {
                                val pm = context.packageManager
                                WidgetOption(
                                    info,
                                    runCatching { pm.getApplicationInfo(info.provider.packageName, 0).loadLabel(pm).toString() }
                                        .getOrDefault(info.provider.packageName),
                                    info.loadLabel(pm).toString(),
                                )
                            }.getOrNull()
                        }.sortedWith(compareBy({ it.app.lowercase() }, { it.label.lowercase() }))
                }.getOrDefault(emptyList())
            }
    }

    val groups =
        remember(providers, query) {
            val term = query.trim()
            providers
                .orEmpty()
                .filter { it.app.contains(term, true) || it.label.contains(term, true) }
                .groupBy { it.info.provider.packageName }
        }
    val list = rememberLazyListState()
    ModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxHeight(0.92f)) {
            Row(Modifier.fillMaxWidth().padding(start = pageInset, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Add widget", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                IconButton(dismiss) { Icon(Icons.Outlined.Close, "Close widget picker") }
            }
            SettingsSearch(query, {
                query = it
                list.requestScrollToItem(0)
            }, "Search apps and widgets")
            LazyColumn(state = list) {
                if (groups.isEmpty()) {
                    item {
                        Text(
                            when {
                                providers == null -> "Loading widgets…"
                                providers.isNullOrEmpty() -> "No widgets available"
                                else -> "No matching widgets"
                            },
                            Modifier.padding(pageInset),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                groups.forEach { (pkg, options) ->
                    item(key = pkg, contentType = "app") {
                        Text(
                            options.first().app,
                            Modifier.padding(start = pageInset, top = 16.dp, end = pageInset, bottom = 4.dp).semantics { heading() },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(options, key = { it.info.provider.flattenToString() }, contentType = { "widget" }) { option ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(onClickLabel = "Add widget") {
                                    dismiss()
                                    controller.add(option.info)
                                }.padding(horizontal = pageInset, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            PreviewImage(option.info)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    option.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val info = option.info
                                if (android.os.Build.VERSION.SDK_INT >= 31 && info.targetCellWidth > 0 && info.targetCellHeight > 0) {
                                    Text(
                                        "${info.targetCellWidth} × ${info.targetCellHeight}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Icon(Icons.Outlined.Add, null, Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

private data class WidgetOption(
    val info: AppWidgetProviderInfo,
    val app: String,
    val label: String,
)

@Composable
private fun PreviewImage(info: AppWidgetProviderInfo) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, info) {
        value =
            withContext(Dispatchers.IO) {
                runCatching {
                    val image = info.loadPreviewImage(context, 0) ?: info.loadIcon(context, 0) ?: return@runCatching null
                    val w = image.intrinsicWidth.coerceAtLeast(1)
                    val h = image.intrinsicHeight.coerceAtLeast(1)
                    val scale = minOf(1f, 320f / maxOf(w, h))
                    image.toBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1)).asImageBitmap()
                }.getOrNull()
            }
    }

    Box(Modifier.size(108.dp, 80.dp), contentAlignment = Alignment.Center) {
        bitmap?.let { Image(it, null, if (info.previewImage == 0) Modifier.size(40.dp) else Modifier.matchParentSize()) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConfirmWidgetPin(
    pin: WidgetPin,
    paused: Boolean,
    respond: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val info = pin.info
    val pkg = info.provider.packageName
    val label by produceState(pkg, pin) {
        value =
            withContext(Dispatchers.IO) {
                runCatching { info.loadLabel(context.packageManager)?.trim() }
                    .getOrNull()
                    ?.takeIf { it.isNotEmpty() } ?: pkg
            }
    }
    ModalBottomSheet(
        onDismissRequest = { respond(false) },
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = pageInset)
                .padding(bottom = pageInset),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                if (paused) "Widgets are paused" else "Add to Widgets page?",
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                PreviewImage(info)
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (label !=
                        pkg
                    ) {
                        Text(pkg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (paused) Text("Resume Android widgets in Kyro settings, then try again from the app.")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton({ respond(false) }) { Text(if (paused) "Close" else "Cancel") }
                if (!paused) Button({ respond(true) }) { Text("Add widget") }
            }
        }
    }
}
