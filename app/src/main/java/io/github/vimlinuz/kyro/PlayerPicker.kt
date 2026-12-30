package io.github.vimlinuz.kyro

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerPicker(
    players: Players,
    dismiss: () -> Unit,
) {
    val manager = LocalContext.current.packageManager

    fun choose(player: Media?) {
        players.select(player)
        dismiss()
    }

    ModalBottomSheet(onDismissRequest = dismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Text("Music player", Modifier.padding(horizontal = 24.dp, vertical = 12.dp), style = MaterialTheme.typography.titleLarge)
            Column(Modifier.selectableGroup()) {
                PlayerChoice("Automatic", "Prefer the app playing audio", players.automatic) { choose(null) }
                players.sessions.forEach { player ->
                    val token = player.controller.sessionToken
                    key(token) {
                        val name = player.controller.packageName
                        val label by produceState(name, name, manager) {
                            value =
                                withContext(Dispatchers.IO) {
                                    try {
                                        manager.getApplicationLabel(manager.getApplicationInfo(name, 0)).toString()
                                    } catch (_: PackageManager.NameNotFoundException) {
                                        name
                                    } catch (_: SecurityException) {
                                        name
                                    }
                                }
                        }
                        val state = if (player.playing) "Playing" else "Paused"
                        val title = player.metadata?.description?.title
                        val detail = if (title.isNullOrBlank()) state else "$state · $title"
                        PlayerChoice(label, detail, !players.automatic && token == players.current?.controller?.sessionToken) {
                            choose(player)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerChoice(
    label: String,
    detail: String,
    selected: Boolean,
    select: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = select)
            .heightIn(min = 72.dp)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RadioButton(selected, onClick = null)
    }
}
