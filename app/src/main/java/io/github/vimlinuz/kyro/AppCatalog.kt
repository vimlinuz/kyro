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
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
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

    private data class IconKey(
        val app: String,
        val themed: Boolean,
        val size: Int,
    )

    private val iconBudget = (Runtime.getRuntime().maxMemory() / 32).coerceIn(2L shl 20, 6L shl 20).toInt()
    private var generation = 0L
    private val icons =
        object : LruCache<IconKey, ImageBitmap>(iconBudget) {
            override fun sizeOf(
                key: IconKey,
                value: ImageBitmap,
            ) = value.asAndroidBitmap().allocationByteCount
        }

    fun cacheStats() = "KyroIcons bytes=${icons.size()} puts=${icons.putCount()} evictions=${icons.evictionCount()}"

    fun trim(critical: Boolean) =
        synchronized(icons) {
            generation++
            if (critical) icons.evictAll() else icons.trimToSize(1024 * 1024)
        }

    private fun invalidate(
        name: String,
        user: UserHandle,
    ) {
        synchronized(icons) {
            generation++
            val prefix = "$user/$name/"
            icons
                .snapshot()
                .keys
                .forEach { if (it.app.startsWith(prefix)) icons.remove(it) }
        }
    }

    // Apply the monochrome transform once on the icon worker before uploading.
    private val grayscale by lazy {
        android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0f) })
    }

    private val loads = SharedLoads<IconKey, ImageBitmap?>(Dispatchers.IO.limitedParallelism(2))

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
            .map<Unit, List<App>> {
                val apps = mutableListOf<App>()
                for (profile in launcher.profiles) {
                    if (!context.profileAvailable(profile)) continue
                    val activities =
                        try {
                            launcher.getActivityList(null, profile)
                        } catch (_: RuntimeException) {
                            continue
                        }
                    for (info in activities) {
                        if (info.componentName.packageName == context.packageName) continue
                        runCatching { App(info) }.getOrNull()?.let(apps::add)
                    }
                }
                apps.sortWith(compareBy(Collator.getInstance()) { it.name })
                apps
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
        themed: Boolean,
        size: Int,
    ): ImageBitmap? = icons.get(IconKey(app.iconKey, themed, size))

    suspend fun icon(
        app: App,
        themed: Boolean,
        size: Int,
    ): ImageBitmap? {
        val key = IconKey(app.iconKey, themed, size)
        icons.get(key)?.let { return it }
        val version = synchronized(icons) { generation }
        return loads.load(key) {
            icons.get(key)?.let { return@load it }
            val image =
                try {
                    val raw = app.info.getIcon(0)
                    val mask = if (themed && Build.VERSION.SDK_INT >= 33) (raw as? AdaptiveIconDrawable)?.monochrome else null
                    val drawable =
                        if (mask != null) {
                            mask.mutate().setTint(android.graphics.Color.WHITE)
                            AdaptiveIconDrawable(0xff303337.toInt().toDrawable(), mask)
                        } else {
                            raw
                        }
                    val badged = context.packageManager.getUserBadgedIcon(drawable, app.info.user).mutate()
                    if (mask == null || app.work) badged.colorFilter = grayscale
                    val pixels = createBitmap(size, size)
                    badged.setBounds(0, 0, size, size)
                    badged.draw(android.graphics.Canvas(pixels))
                    pixels.prepareToDraw()
                    pixels.asImageBitmap()
                } catch (_: RuntimeException) {
                    return@load null
                }
            synchronized(icons) { if (version == generation) icons.put(key, image) }
            image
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
