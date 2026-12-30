package io.github.vimlinuz.kyro

import android.app.Notification
import android.app.PendingIntent
import android.content.pm.ShortcutInfo
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.booleanPreferencesKey

internal val previews = Toggle(booleanPreferencesKey("notificationPreviews"), "Notifications in app menus", false)
internal val notificationActions = Toggle(booleanPreferencesKey("notificationActions"), "Show notification actions", false)
internal val dismissal = Toggle(booleanPreferencesKey("notificationDismiss"), "Allow dismissal", false)
internal val conversations = Toggle(booleanPreferencesKey("notificationChats"), "Conversation shortcuts", false)

private data class MenuItems(
    val alerts: List<StatusBarNotification> = emptyList(),
    val chats: List<ShortcutInfo> = emptyList(),
)

private fun MediaAccess.menuItems(
    app: App,
    showAlerts: Boolean,
    showChats: Boolean,
): MenuItems {
    val alerts =
        visibleNotifications()
            .filter {
                it.user == app.info.user && it.packageName == app.info.componentName.packageName
            }.sortedByDescending { it.postTime }
    val chats =
        if (showChats && Build.VERSION.SDK_INT >= 31) {
            val ranking = NotificationListenerService.Ranking()
            val rankings = currentRanking
            alerts
                .mapNotNull {
                    if (rankings.getRanking(it.key, ranking)) ranking.conversationShortcutInfo else null
                }.filter { it.isEnabled && it.activity == app.info.componentName && it.userHandle == app.info.user }
                .distinctBy { it.id }
        } else {
            emptyList()
        }
    return MenuItems(if (showAlerts) alerts else emptyList(), chats)
}

@Composable
internal fun NotificationMenu(
    app: App,
    menu: AppMenu,
    existing: List<ShortcutInfo>,
) {
    val options = LocalOptions.current
    val showAlerts = options[previews.key] == true
    val showChats = options[conversations.key] == true && Build.VERSION.SDK_INT >= 31
    if (!showAlerts && !showChats) return
    val read =
        remember(app, showAlerts, showChats) {
            val load: MediaAccess.() -> MenuItems = { menuItems(app, showAlerts, showChats) }
            load
        }
    val items = notificationSnapshot(true, MenuItems(), read)
    items.chats.filterNot { chat -> existing.any { it.id == chat.id } }.forEach { chat ->
        DropdownMenuItem(text = { Text(chat.shortLabel.toString()) }, onClick = {
            menu.selected = null
            menu.launch(app, chat)
        })
    }
    if (items.alerts.isEmpty()) return
    var expanded by remember(app) { mutableStateOf(false) }
    DropdownMenuItem(
        text = { Text(if (expanded) "Hide notifications" else "Notifications (${items.alerts.size})") },
        onClick = { expanded = !expanded },
    )
    if (!expanded) return
    items.alerts.forEach { alert ->
        NotificationEntry(alert, options[notificationActions.key] == true, options[dismissal.key] == true) { menu.selected = null }
    }
}

@Composable
private fun NotificationEntry(
    alert: StatusBarNotification,
    actions: Boolean,
    dismiss: Boolean,
    close: () -> Unit,
) {
    val context = LocalContext.current
    val notification = alert.notification

    fun unavailable() = Toast.makeText(context, "Notification unavailable", Toast.LENGTH_SHORT).show()

    fun available(): Boolean =
        MediaAccess.connected.value != null && context.profileAvailable(alert.user) &&
            context.getSystemService(android.app.KeyguardManager::class.java)?.isDeviceLocked == false

    fun send(intent: PendingIntent) {
        if (!available() || intent.creatorUserHandle != alert.user) return unavailable()
        close()
        try {
            intent.send()
        } catch (_: PendingIntent.CanceledException) {
            unavailable()
        } catch (_: RuntimeException) {
            unavailable()
        }
    }
    val extras = notification.extras
    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
    val body = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()
    DropdownMenuItem(
        text = {
            Column(Modifier.padding(vertical = 8.dp)) {
                Text(title.ifBlank { "Notification" }, maxLines = 2)
                if (!body.isNullOrBlank()) Text(body, style = MaterialTheme.typography.bodySmall, maxLines = 6)
            }
        },
        enabled = notification.contentIntent != null,
        onClick = { notification.contentIntent?.let(::send) },
    )
    if (actions) {
        notification.actions.orEmpty().forEach { action ->
            val intent = action.actionIntent ?: return@forEach
            if ((Build.VERSION.SDK_INT < 31 || !action.isAuthenticationRequired) && action.remoteInputs.isNullOrEmpty() &&
                !action.title.isNullOrBlank()
            ) {
                DropdownMenuItem(text = { Text(action.title.toString()) }, onClick = { send(intent) })
            }
        }
    }
    if (dismiss && alert.isClearable) {
        DropdownMenuItem(text = { Text("Dismiss") }, onClick = {
            try {
                if (!available()) return@DropdownMenuItem unavailable()
                MediaAccess.connected.value?.cancelNotification(alert.key) ?: unavailable()
            } catch (_: SecurityException) {
                unavailable()
            }
        })
    }
}
