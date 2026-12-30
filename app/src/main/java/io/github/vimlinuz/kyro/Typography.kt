package io.github.vimlinuz.kyro

import android.graphics.Typeface
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal val LocalClockFont = staticCompositionLocalOf<FontFamily> { FontFamily.Default }
internal val LocalAppFont = staticCompositionLocalOf<FontFamily> { FontFamily.Default }

@Composable
internal fun importedFont(
    values: Preferences,
    key: String,
): FontFamily {
    if (values.choice(key, "") != "Imported") return FontFamily.Default
    val context = LocalContext.current
    val version = values.choice(key + "Version", "")
    return produceState<FontFamily>(FontFamily.Default, version, key) {
        value =
            withContext(Dispatchers.IO) {
                runCatching { Typeface.Builder(File(context.noBackupFilesDir, key)).build()?.let { FontFamily(it) } }.getOrNull()
                    ?: FontFamily.Default
            }
    }.value
}

@Composable
internal fun ImportFont(key: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    val valid =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                val dir = context.noBackupFilesDir
                                val temp = File.createTempFile("font", ".tmp", dir)
                                try {
                                    requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                                        temp.outputStream().use { out ->
                                            val buffer = ByteArray(8192)
                                            var total = 0
                                            while (true) {
                                                val size = input.read(buffer)
                                                if (size < 0) break
                                                total += size
                                                require(total <= 16 * 1024 * 1024)
                                                out.write(buffer, 0, size)
                                            }
                                        }
                                    }
                                    requireNotNull(Typeface.Builder(temp).build())
                                    temp.renameTo(File(dir, key))
                                } finally {
                                    temp.delete()
                                }
                            }.getOrDefault(false)
                        }
                    if (valid) {
                        context.saveOptions {
                            it[stringPreferencesKey(key)] = "Imported"
                            it[stringPreferencesKey(key + "Version")] = System.currentTimeMillis().toString()
                        }
                    } else {
                        Toast.makeText(context, "Choose a valid TTF or OTF font up to 16 MB", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    TextButton(
        {
            picker
                .launch(
                    arrayOf(
                        "font/*",
                        "application/octet-stream",
                        "application/x-font-ttf",
                        "application/x-font-opentype",
                        "application/font-sfnt",
                    ),
                )
        },
    ) { Text("Import font") }
}

@Composable
internal fun CustomDate(
    values: Preferences,
    key: String,
) {
    var editing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    TextButton({ editing = true }) { Text("Custom date format") }
    if (!editing) return
    var pattern by remember {
        mutableStateOf((if (key == "date") values.choice(key, "EEEE · dd MMM") else values.widgetDatePattern()).removePrefix("Hidden"))
    }
    val locale = LocalConfiguration.current.locales[0]
    val preview =
        runCatching {
            LocalDate.now().format(DateTimeFormatter.ofPattern(pattern, locale))
        }.getOrNull()?.takeIf { it.isNotBlank() && it.length <= 48 }
    AlertDialog(onDismissRequest = { editing = false }, title = { Text("Date format") }, text = {
        OutlinedTextField(
            pattern,
            { pattern = it.take(40) },
            singleLine = true,
            label = { Text("Example  EEE, MMM d") },
            isError = preview == null,
            supportingText = { Text(preview ?: "Enter a valid date format") },
        )
    }, confirmButton = {
        TextButton({
            scope.launch { context.saveOptions { it[stringPreferencesKey(key)] = pattern } }
            editing = false
        }, enabled = preview != null) { Text("Save") }
    }, dismissButton = { TextButton({ editing = false }) { Text("Cancel") } })
}
