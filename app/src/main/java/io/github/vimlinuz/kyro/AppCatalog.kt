package io.github.vimlinuz.kyro

import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.UserHandle
import android.util.LruCache
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.Collator

internal class App(
    val info: LauncherActivityInfo,
) {
    val name =
        info.label
            .toString()
            .trim()
            .ifBlank { info.componentName.packageName }
    val key = "${info.user}/${info.componentName.flattenToString()}"
    val letter = name.first().uppercaseChar().takeIf { it.isLetter() } ?: '#'
}

internal class AppCatalog(
    private val context: Context,
) {
    private val launcher = requireNotNull(context.getSystemService(LauncherApps::class.java))
    private val icons = LruCache<App, ImageBitmap>(128)
    private val iconLoader = Dispatchers.IO.limitedParallelism(2)

    val apps =
        callbackFlow {
            val callback =
                object : LauncherApps.Callback() {
                    private fun refresh() {
                        trySend(Unit)
                    }

                    override fun onPackageAdded(
                        name: String,
                        user: UserHandle,
                    ) = refresh()

                    override fun onPackageRemoved(
                        name: String,
                        user: UserHandle,
                    ) = refresh()

                    override fun onPackageChanged(
                        name: String,
                        user: UserHandle,
                    ) = refresh()

                    override fun onPackagesAvailable(
                        names: Array<String>,
                        user: UserHandle,
                        replacing: Boolean,
                    ) = refresh()

                    override fun onPackagesUnavailable(
                        names: Array<String>,
                        user: UserHandle,
                        replacing: Boolean,
                    ) = refresh()
                }
            launcher.registerCallback(callback, android.os.Handler(android.os.Looper.getMainLooper()))
            trySend(Unit)
            awaitClose { launcher.unregisterCallback(callback) }
        }.conflate()
            .map {
                val collator = Collator.getInstance()
                launcher.profiles
                    .flatMap { profile ->
                        try {
                            launcher.getActivityList(null, profile)
                        } catch (_: SecurityException) {
                            emptyList()
                        }
                    }.filter { it.componentName.packageName != context.packageName }
                    .map(::App)
                    .sortedWith(compareBy(collator) { it.name })
            }.flowOn(Dispatchers.IO)

    fun cachedIcon(app: App): ImageBitmap? = icons.get(app)

    suspend fun icon(app: App): ImageBitmap? =
        cachedIcon(app) ?: withContext(iconLoader) {
            cachedIcon(app)?.let { return@withContext it }
            val size = (32 * context.resources.displayMetrics.density).toInt()
            runCatching {
                app.info
                    .getBadgedIcon(0)
                    .toBitmap(size, size)
                    .also { it.prepareToDraw() }
                    .asImageBitmap()
                    .also { icons.put(app, it) }
            }.getOrNull()
        }

    suspend fun shortcuts(app: App): List<ShortcutInfo>? =
        withContext(Dispatchers.IO) {
            try {
                if (!launcher.hasShortcutHostPermission()) return@withContext null
                val query =
                    LauncherApps
                        .ShortcutQuery()
                        .setPackage(app.info.componentName.packageName)
                        .setActivity(app.info.componentName)
                        .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC)
                launcher
                    .getShortcuts(query, app.info.user)
                    .orEmpty()
                    .filter { it.isEnabled }
                    .sortedBy { it.rank }
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalStateException) {
                emptyList()
            }
        }

    fun details(app: App) =
        start(app) {
            launcher.startAppDetailsActivity(app.info.componentName, app.info.user, null, null)
        }

    fun launch(
        app: App,
        shortcut: ShortcutInfo? = null,
    ) = start(app) {
        if (shortcut == null) {
            launcher.startMainActivity(app.info.componentName, app.info.user, null, null)
        } else {
            launcher.startShortcut(shortcut, null, null)
        }
    }

    private fun start(
        app: App,
        action: () -> Unit,
    ): Boolean =
        try {
            action()
            true
        } catch (_: RuntimeException) {
            Toast.makeText(context, "Unable to open ${app.name}", Toast.LENGTH_SHORT).show()
            false
        }
}
