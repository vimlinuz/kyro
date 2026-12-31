package io.github.vimlinuz.kyro

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Device-local, deliberately excluded from settings exports.
internal val searchFolder = stringPreferencesKey("searchFolder")

@Composable
internal fun FolderOptions(values: Preferences) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val current = values[searchFolder]
    val enabled = values[searchPrefixes] != false && SearchPrefix.Files.enabled(values)
    var busy by remember { mutableStateOf(false) }

    fun change(folder: Uri?) {
        if (busy) return
        busy = true
        scope.launch {
            val resolver = context.contentResolver
            val read = Intent.FLAG_GRANT_READ_URI_PERMISSION
            try {
                withContext(Dispatchers.IO) {
                    if (folder != null) resolver.takePersistableUriPermission(folder, read)
                    if (folder?.toString() == current) return@withContext
                    try {
                        context.preferences.edit { if (folder == null) it.remove(searchFolder) else it[searchFolder] = folder.toString() }
                    } catch (e: Exception) {
                        if (folder != null) resolver.releasePersistableUriPermission(folder, read)
                        throw e
                    }
                    if (current != null) {
                        try {
                            resolver.releasePersistableUriPermission(current.toUri(), read)
                        } catch (_: SecurityException) {
                            // Android already revoked the previous grant.
                        }
                    }
                }
            } catch (e: Exception) {
                coroutineContext.ensureActive()
                Toast.makeText(context, "Could not update folder access", Toast.LENGTH_SHORT).show()
            } finally {
                busy = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { if (it != null) change(it) }
    Text("Search file names directly inside one folder. Subfolders are excluded.")
    if (current != null) Text(current.toUri().lastPathSegment.orEmpty())
    Row {
        if (enabled) {
            TextButton({ picker.launch(null) }, enabled = !busy) {
                Text(if (current == null) "Choose folder" else "Change folder")
            }
        }
        if (current != null) TextButton({ change(null) }, enabled = !busy) { Text("Forget folder") }
    }
}

internal data class FoundFile(
    val name: String,
    val id: String,
    val type: String,
)

internal fun List<FoundFile>.matchingFiles(term: String): List<FoundFile> =
    asSequence().filter { it.name.contains(term, ignoreCase = true) }.take(20).toList()

internal suspend fun Context.listSearchFiles(folder: String): List<FoundFile>? =
    withContext(Dispatchers.IO) {
        val tree = folder.toUri()
        val columns = arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE)
        try {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            contentResolver.query(children, columns, null, null, null)?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        coroutineContext.ensureActive()
                        val name = cursor.getString(0) ?: continue
                        val id = cursor.getString(1) ?: continue
                        val mime = cursor.getString(2) ?: "*/*"
                        if (mime == Document.MIME_TYPE_DIR) continue
                        add(FoundFile(name, id, mime))
                    }
                }
            }
        } catch (_: RuntimeException) {
            coroutineContext.ensureActive()
            null
        }
    }

// A null listing is still loading. A completed listing with null files means access failed.
internal class FileListing(val files: List<FoundFile>?)

@Composable
internal fun rememberFileListing(
    folder: String?,
    requested: Boolean,
): FileListing? {
    if (folder == null) return null
    val context = LocalContext.current
    val wantsFiles by rememberUpdatedState(requested)
    var listing by remember(folder) { mutableStateOf<FileListing?>(null) }
    // Keep the same read alive even if the user temporarily removes the slash.
    LaunchedEffect(folder) {
        snapshotFlow { wantsFiles }.first { it }
        listing = FileListing(context.listSearchFiles(folder))
    }
    return listing
}
