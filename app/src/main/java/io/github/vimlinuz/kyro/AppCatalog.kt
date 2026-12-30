package io.github.vimlinuz.kyro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.LruCache
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.drawable.toDrawable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.Collator

internal class App(
    val info: LauncherActivityInfo,
) {
    val work = info.user != Process.myUserHandle()
    val name =
        info.label
            .toString()
            .trim()
            .ifBlank { info.componentName.packageName }
    val key = "${info.user}/${info.componentName.flattenToString()}"
    val iconKey = key + "/" + info.applicationInfo.sourceDir
    val letter = name.first().uppercaseChar().takeIf { it.isLetter() } ?: '#'
}

internal fun Context.profileAvailable(user: UserHandle): Boolean =
    try {
        val users = getSystemService(UserManager::class.java)
        users != null && users.isUserUnlocked(user) && (user == Process.myUserHandle() || !users.isQuietModeEnabled(user))
    } catch (_: RuntimeException) {
        false
    }

internal data class AppAction(
    val app: App,
    val shortcut: ShortcutInfo,
)

internal class AppCatalog(
    private val context: Context,
) {
    private val launcher by lazy { requireNotNull(context.getSystemService(LauncherApps::class.java)) }
    private val iconBudget = (Runtime.getRuntime().maxMemory() / 32).coerceIn(2L shl 20, 6L shl 20).toInt()
    private val icons =
        object : LruCache<Pair<String, Boolean>, ImageBitmap>(iconBudget) {
            override fun sizeOf(
                key: Pair<String, Boolean>,
                value: ImageBitmap,
            ) = value.width * value.height * 4
        }

    fun trim(critical: Boolean) {
        if (critical) icons.evictAll() else icons.trimToSize(1024 * 1024)
    }

    private fun invalidate(
        name: String,
        user: UserHandle,
    ) {
        val prefix = "$user/$name/"
        icons
            .snapshot()
            .keys
            .filter { it.first.startsWith(prefix) }
            .forEach { icons.remove(it) }
    }

    // Apply the monochrome transform once on the icon worker before uploading.
    private val grayscale by lazy {
        android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0f) })
    }

    private val locks = Array(16) { kotlinx.coroutines.sync.Mutex() }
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
                    ) {
                        invalidate(name, user)
                        refresh()
                    }

                    override fun onPackageRemoved(
                        name: String,
                        user: UserHandle,
                    ) {
                        invalidate(name, user)
                        refresh()
                    }

                    override fun onPackageChanged(
                        name: String,
                        user: UserHandle,
                    ) {
                        invalidate(name, user)
                        refresh()
                    }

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
            val profiles =
                object : BroadcastReceiver() {
                    override fun onReceive(
                        context: Context,
                        intent: Intent,
                    ) {
                        trySend(Unit)
                    }
                }
            val filter =
                IntentFilter(Intent.ACTION_MANAGED_PROFILE_AVAILABLE).apply {
                    addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
                    addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
                    addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
                    addAction(Intent.ACTION_MANAGED_PROFILE_UNLOCKED)
                }
            ContextCompat.registerReceiver(context, profiles, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            trySend(Unit)
            awaitClose {
                launcher.unregisterCallback(callback)
                context.unregisterReceiver(profiles)
            }
        }.conflate()
            .map {
                val collator = Collator.getInstance()
                launcher.profiles
                    .flatMap { profile ->
                        try {
                            if (!context.profileAvailable(profile)) {
                                emptyList()
                            } else {
                                launcher
                                    .getActivityList(null, profile)
                                    .filter { it.componentName.packageName != context.packageName }
                                    .mapNotNull { runCatching { App(it) }.getOrNull() }
                            }
                        } catch (_: RuntimeException) {
                            emptyList()
                        }
                    }.sortedWith(compareBy(collator) { it.name })
            }.retryWhen { cause, attempt ->
                if (cause !is RuntimeException || attempt >= 2) {
                    false
                } else {
                    kotlinx.coroutines.delay(500)
                    true
                }
            }.catch { if (it is RuntimeException) emit(emptyList()) else throw it }
            .flowOn(Dispatchers.IO)

    fun cachedIcon(
        app: App,
        themed: Boolean = false,
    ): ImageBitmap? = icons.get(app.iconKey to themed)

    suspend fun icon(
        app: App,
        themed: Boolean = false,
    ): ImageBitmap? =
        cachedIcon(app, themed) ?: withContext(iconLoader) {
            locks[app.iconKey.hashCode() and 15].withLock {
                cachedIcon(app, themed)?.let { return@withLock it }
                coroutineContext.ensureActive()
                val size = (32 * context.resources.displayMetrics.density).toInt()
                try {
                    val raw = app.info.getIcon(0)
                    coroutineContext.ensureActive()
                    val mask = if (themed && Build.VERSION.SDK_INT >= 33) (raw as? AdaptiveIconDrawable)?.monochrome else null
                    val drawable =
                        if (mask != null) {
                            mask.mutate().setTint(android.graphics.Color.WHITE)
                            AdaptiveIconDrawable(0xff303337.toInt().toDrawable(), mask)
                        } else {
                            raw
                        }
                    val source = context.packageManager.getUserBadgedIcon(drawable, app.info.user).toBitmap(size, size)
                    val pixels = createBitmap(size, size)
                    val paint = android.graphics.Paint().apply { colorFilter = grayscale }
                    android.graphics.Canvas(pixels).drawBitmap(source, null, android.graphics.Rect(0, 0, size, size), paint)
                    coroutineContext.ensureActive()
                    pixels.prepareToDraw()
                    pixels
                        .asImageBitmap()
                        .also { icons.put(app.iconKey to themed, it) }
                } catch (failure: RuntimeException) {
                    coroutineContext.ensureActive()
                    null
                }
            }
        }

    suspend fun actionIndex(apps: List<App>): SearchIndex<AppAction> =
        withContext(Dispatchers.IO) {
            val actions =
                apps.groupBy { it.info.user }.flatMap { (user, visible) ->
                    val owners = visible.associateBy { it.info.componentName }
                    val query =
                        LauncherApps.ShortcutQuery().setQueryFlags(
                            LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC,
                        )
                    try {
                        if (!context.profileAvailable(user) || !launcher.hasShortcutHostPermission()) return@flatMap emptyList()
                        launcher.getShortcuts(query, user).orEmpty().mapNotNull { shortcut ->
                            val owner = owners[shortcut.activity] ?: return@mapNotNull null
                            if (shortcut.userHandle != user || shortcut.getPackage() != owner.info.componentName.packageName ||
                                !shortcut.isEnabled ||
                                shortcut.shortLabel.isNullOrBlank()
                            ) {
                                return@mapNotNull null
                            }
                            AppAction(owner, shortcut)
                        }
                    } catch (_: SecurityException) {
                        emptyList()
                    } catch (_: IllegalStateException) {
                        // A profile can lock while its shortcuts are being queried.
                        emptyList()
                    }
                }
            SearchIndex(
                actions.sortedBy { it.shortcut.rank },
                aliases = { setOf(it.app.name, "${it.app.name} ${it.shortcut.shortLabel}") },
            ) {
                it.shortcut.shortLabel.toString()
            }
        }

    suspend fun shortcuts(app: App): List<ShortcutInfo>? =
        withContext(Dispatchers.IO) {
            try {
                if (!context.profileAvailable(app.info.user) || !launcher.hasShortcutHostPermission()) return@withContext null
                val query =
                    LauncherApps
                        .ShortcutQuery()
                        .setPackage(app.info.componentName.packageName)
                        .setActivity(app.info.componentName)
                        .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC)
                launcher
                    .getShortcuts(query, app.info.user)
                    .orEmpty()
                    .filter {
                        it.isEnabled && it.activity == app.info.componentName && it.userHandle == app.info.user &&
                            it.getPackage() == app.info.componentName.packageName
                    }.sortedBy { it.rank }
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
            check(
                shortcut.isEnabled && shortcut.userHandle == app.info.user && shortcut.activity == app.info.componentName &&
                    shortcut.getPackage() == app.info.componentName.packageName,
            )
            launcher.startShortcut(shortcut, null, null)
        }
    }

    private fun start(
        app: App,
        action: () -> Unit,
    ): Boolean =
        try {
            check(context.profileAvailable(app.info.user))
            action()
            true
        } catch (_: RuntimeException) {
            Toast.makeText(context, "Unable to open ${app.name}", Toast.LENGTH_SHORT).show()
            false
        }
}
