package io.github.vimlinuz.kyro

import android.app.Notification
import android.os.UserHandle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

internal val drawerBadge = Pick("drawerBadge", "App drawer indicators", "Off", listOf("Off", "Dot", "Count"), "badge notifications")
internal val searchBadge = Pick("searchBadge", "Search indicators", "Off", drawerBadge.options, "badge notifications")

internal data class NotificationOwner(
    val user: UserHandle,
    val packageName: String,
)

internal val App.owner get() = NotificationOwner(info.user, info.componentName.packageName)

internal fun eligibleAlert(
    ongoing: Boolean,
    flags: Int,
    visibility: Int,
) = !ongoing && flags and Notification.FLAG_GROUP_SUMMARY == 0 && visibility != Notification.VISIBILITY_SECRET

class MediaAccess : NotificationListenerService() {
    internal val revision = MutableStateFlow(0L)

    override fun onListenerConnected() {
        connected.value = this
    }

    override fun onListenerDisconnected() {
        connected.compareAndSet(this, null)
    }

    override fun onDestroy() {
        connected.compareAndSet(this, null)
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = changed()

    override fun onNotificationRemoved(sbn: StatusBarNotification) = changed()

    override fun onNotificationRankingUpdate(rankingMap: RankingMap) = changed()

    private fun changed() {
        if (revision.subscriptionCount.value > 0) revision.update { it + 1 }
    }

    internal fun visibleNotifications(): List<StatusBarNotification> =
        try {
            val allowed = mutableMapOf<UserHandle, Boolean>()
            activeNotifications.orEmpty().filter {
                eligibleAlert(it.isOngoing, it.notification.flags, it.notification.visibility) &&
                    allowed.getOrPut(it.user) { profileAvailable(it.user) }
            }
        } catch (_: RuntimeException) {
            emptyList()
        }

    companion object {
        internal val connected = MutableStateFlow<MediaAccess?>(null)
    }
}

// Drop the entire snapshot when the page leaves the foreground, including on screen lock.
@Composable
internal fun <T> notificationSnapshot(
    enabled: Boolean,
    empty: T,
    read: MediaAccess.() -> T,
): T {
    if (!enabled || LocalLifecycleOwner.current.lifecycle
            .currentStateAsState()
            .value != Lifecycle.State.RESUMED
    ) {
        return empty
    }
    val listener by MediaAccess.connected.collectAsStateWithLifecycle()
    val service = listener ?: return empty
    return androidx.compose.runtime.key(service, read) {
        val updates =
            remember(service, read) {
                service.revision
                    .map {
                        try {
                            service.read()
                        } catch (_: RuntimeException) {
                            empty
                        }
                    }.flowOn(Dispatchers.IO)
            }
        updates.collectAsStateWithLifecycle(empty).value
    }
}

internal fun Preferences.badgeStyle(search: Boolean): String {
    val setting = if (search) searchBadge else drawerBadge
    return choice(setting.key, setting.default)
}

@Composable
internal fun notificationCounts(style: String): Map<NotificationOwner, Int> =
    notificationSnapshot(style != "Off", emptyMap()) {
        val rankings = currentRanking
        val ranking = NotificationListenerService.Ranking()
        visibleNotifications()
            .filter {
                rankings.getRanking(it.key, ranking) && ranking.canShowBadge()
            }.groupingBy { NotificationOwner(it.user, it.packageName) }
            .eachCount()
    }

internal fun Map<NotificationOwner, Int>.forApp(app: App) = if (isEmpty()) 0 else this[app.owner] ?: 0
