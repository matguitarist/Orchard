package io.github.matguitarist.orchard.data

import io.github.matguitarist.orchard.system.IconRepository

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.text.Collator

/** The app's activity as icon packs and per-app choices name it: "pkg/fully.qualified.Cls". */
val AppEntry.componentId: String get() = "${component.packageName}/${component.className}"

data class AppEntry(
    val key: AppKey,
    val component: ComponentName,
    val user: UserHandle,
    val label: String,
    /** Badged by Android: an app from the work profile carries the briefcase. */
    val icon: ImageBitmap,
    val isWork: Boolean,
    /** Personal, work profile or private space (S-042). */
    val profile: Profile = if (isWork) Profile.Work else Profile.Personal,
    /** False for apps built into the phone: they can't be uninstalled, so the alert offers only Remove. */
    val canUninstall: Boolean = true,
    /** Where the App Library files it (S-015): the owner's choice (S-017), or else Orchard's guess. */
    val category: Category = Category.Other,
    /** When the app was first installed, for Recently Added (S-015). */
    val installedAt: Long = 0,
)

/** A shortcut of an app (S-018): in its long-press menu, or pinned to a page. */
class ShortcutEntry(val key: ShortcutKey, val info: ShortcutInfo, val label: String, val icon: ImageBitmap?)

/** What one read of LauncherApps found, and which profiles it covered. */
class InstalledApps(
    val apps: List<AppEntry>,
    val readSerials: Set<Long>,
    val personalSerial: Long,
    /** The work profile and private space, paused or locked or not (S-042). */
    val profiles: List<ProfileState> = emptyList(),
)

/** Every app that can be opened, in every profile, from LauncherApps. */
class AppsRepository(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    var onChange: (() -> Unit)? = null
    /** An app changed its shortcuts: a pinned one may have been renamed, disabled or removed (S-018). */
    var onShortcutsChange: (() -> Unit)? = null
    /** shared/categories.json, packed as an asset. */
    private val categories: CategoryMap by lazy {
        runCatching { context.assets.open("categories.json").bufferedReader().use { CategoryMap.parse(it.readText()) } }
            .getOrDefault(CategoryMap.Empty)
    }

    private val callback = object : LauncherApps.Callback() {
        // A changed package's icons are drawn again (S-035).
        private fun changed(vararg names: String) { names.forEach(icons::invalidate); onChange?.invoke() }
        override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageAdded(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageChanged(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackagesAvailable(names: Array<out String>, user: UserHandle, replacing: Boolean) = changed(*names)
        override fun onPackagesUnavailable(names: Array<out String>, user: UserHandle, replacing: Boolean) = changed(*names)
        override fun onShortcutsChanged(packageName: String, shortcuts: MutableList<ShortcutInfo>, user: UserHandle) { onShortcutsChange?.invoke() }
    }

    /** A work profile paused or turned on, a private space locked or unlocked, one added or removed (S-042). */
    private val profileReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { onChange?.invoke() }
    }

    init {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
            addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                addAction(Intent.ACTION_PROFILE_AVAILABLE)
                addAction(Intent.ACTION_PROFILE_UNAVAILABLE)
                addAction(Intent.ACTION_PROFILE_ADDED)
                addAction(Intent.ACTION_PROFILE_REMOVED)
            }
        }
        context.registerReceiver(profileReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
    }

    /** Personal, work profile, or (Android 15 and later) private space. */
    private fun kindOf(user: UserHandle, me: UserHandle): Profile {
        if (user == me) return Profile.Personal
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            val type = runCatching { launcherApps.getLauncherUserInfo(user)?.userType }.getOrNull()
            if (type == UserManager.USER_TYPE_PROFILE_PRIVATE) return Profile.Private
        }
        return Profile.Work
    }

    /**
     * Pauses or turns on the work profile, locks or unlocks the private space (S-042). Android asks for the
     * screen lock first when it needs to; the profile broadcast then reloads the apps.
     */
    fun setLocked(serial: Long, locked: Boolean) {
        val user = users.getUserForSerialNumber(serial) ?: return
        runCatching { users.requestQuietModeEnabled(locked, user) }
            .onFailure { android.util.Log.w("Orchard.Profiles", "quiet mode refused", it) }
    }

    /** Every icon, drawn and cached the one way (S-035). */
    val icons = IconRepository(context)
    val packs get() = icons.packs

    /** Bounded pool for parallel icon rendering across CPU cores. */
    private val renderPool = Dispatchers.Default.limitedParallelism(4)

    /** The style and theme the last load drew in: shortcuts read later are drawn the same. */
    @Volatile private var drawing = IconStyle() to false

    suspend fun load(chosen: Map<String, Category> = emptyMap(), style: IconStyle = IconStyle(), icons: Map<String, IconChoice> = emptyMap(), systemDark: Boolean = false): InstalledApps = coroutineScope {
        val me = android.os.Process.myUserHandle()
        drawing = style to systemDark
        val collator = Collator.getInstance()
        val all = launcherApps.profiles
        val kinds = all.associateWith { kindOf(it, me) }
        val profiles = all.filter { users.isUserRunning(it) && !users.isQuietModeEnabled(it) }
        val states = all.filter { it != me }.map { user ->
            ProfileState(kinds.getValue(user), users.getSerialNumberForUser(user), locked = user !in profiles)
        }
        val raw = profiles.flatMap { user ->
            val serial = users.getSerialNumberForUser(user)
            val kind = kinds.getValue(user)
            launcherApps.getActivityList(null, user)
                .filter { it.componentName.packageName != context.packageName }
                .map { info -> Triple(info, serial, kind) }
        }
        val apps = raw.map { (info, serial, kind) ->
            async(renderPool) {
                AppEntry(
                    key = AppKey(info.componentName.flattenToString(), serial),
                    component = info.componentName,
                    user = info.user,
                    label = info.label.toString(),
                    icon = this@AppsRepository.icons.app(info, serial, style, systemDark, icons),
                    isWork = kind == Profile.Work,
                    profile = kind,
                    canUninstall = info.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM == 0,
                    category = categories.of(info.componentName.packageName, info.applicationInfo.category, chosen),
                    installedAt = info.firstInstallTime,
                )
            }
        }.awaitAll().sortedWith(compareBy(collator) { it.label })
        InstalledApps(apps, profiles.mapTo(HashSet()) { users.getSerialNumberForUser(it) }, users.getSerialNumberForUser(me), states)
    }

    /** [app]'s own icon in [style]'s shape, without the pack or its choice: Edit Icon's first row (S-031). */
    fun ownIcon(app: AppEntry, style: IconStyle, systemDark: Boolean): ImageBitmap? {
        val info = launcherApps.getActivityList(app.component.packageName, app.user).firstOrNull { it.componentName == app.component } ?: return null
        return icons.own(info, app.key.userSerial, style, systemDark)
    }

    fun launch(app: AppEntry, bounds: Rect?, options: Bundle?) {
        launcherApps.startMainActivity(app.component, app.user, bounds, options)
    }

    /**
     * [app]'s own shortcuts for its long-press menu (S-018): the ones in its manifest first, then the ones it
     * added while running, each in the app's order, four at most. Empty when Orchard isn't the Home app.
     */
    fun shortcutsOf(app: AppEntry): List<ShortcutEntry> = query(app.user) {
        setPackage(app.component.packageName)
        setActivity(app.component)
        setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC)
    }
        .filter { it.isEnabled }
        .sortedWith(compareBy<ShortcutInfo> { if (it.isDeclaredInManifest) 0 else 1 }.thenBy { it.rank })
        .take(MENU_SHORTCUTS)
        .map { entry(it, app.key.userSerial) }

    /** Every app's own shortcuts, in every profile Android lets Orchard read, for Search; no icons yet. */
    fun allShortcuts(): List<ShortcutInfo> = launcherApps.profiles.flatMap { user ->
        query(user) { setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC) }
    }.filter { it.isEnabled }

    /** The pinned shortcuts behind [keys], as they are now. One the app has removed or disabled is left out. */
    fun pinned(keys: Collection<ShortcutKey>): Map<ShortcutKey, ShortcutEntry> {
        val byUser = launcherApps.profiles.associateBy { users.getSerialNumberForUser(it) }
        return keys.groupBy { it.packageName to it.userSerial }.flatMap { (pkgUser, wanted) ->
            val user = byUser[pkgUser.second] ?: return@flatMap emptyList()
            query(user) {
                setPackage(pkgUser.first)
                setShortcutIds(wanted.map { it.id })
                setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
            }.filter { it.isEnabled }.map { entry(it, pkgUser.second) }
        }.associateBy { it.key }
    }

    fun keyOf(info: ShortcutInfo) = ShortcutKey(info.`package`, info.id, users.getSerialNumberForUser(info.userHandle))

    fun entry(info: ShortcutInfo, serial: Long = users.getSerialNumberForUser(info.userHandle)): ShortcutEntry {
        val (style, dark) = drawing
        val icon = icons.shortcut(info, serial, style, dark)
        val label = (info.shortLabel ?: info.longLabel ?: "").toString()
        return ShortcutEntry(ShortcutKey(info.`package`, info.id, serial), info, label, icon)
    }

    fun launchShortcut(entry: ShortcutEntry, bounds: Rect?, options: Bundle?) {
        launcherApps.startShortcut(entry.info, bounds, options)
    }

    /** Takes a shortcut off the Home Screen: Orchard stops pinning it, keeping the app's other pins. */
    fun unpin(key: ShortcutKey) {
        val user = launcherApps.profiles.firstOrNull { users.getSerialNumberForUser(it) == key.userSerial } ?: return
        val still = query(user) {
            setPackage(key.packageName)
            setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
        }.map { it.id }.filter { it != key.id }
        runCatching { launcherApps.pinShortcuts(key.packageName, still, user) }
    }

    fun canReadShortcuts(): Boolean = launcherApps.hasShortcutHostPermission()

    /** Only the Home app may read shortcuts; a locked profile throws. Both give nothing. */
    private fun query(user: UserHandle, build: LauncherApps.ShortcutQuery.() -> Unit): List<ShortcutInfo> {
        if (!launcherApps.hasShortcutHostPermission()) return emptyList()
        return runCatching { launcherApps.getShortcuts(LauncherApps.ShortcutQuery().apply(build), user) }.getOrNull().orEmpty()
    }

    fun close() {
        launcherApps.unregisterCallback(callback)
        runCatching { context.unregisterReceiver(profileReceiver) }
    }

    private companion object {
        const val MENU_SHORTCUTS = 4
    }
}
