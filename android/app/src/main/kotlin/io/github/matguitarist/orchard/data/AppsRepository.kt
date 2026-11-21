package io.github.matguitarist.orchard.data

import io.github.matguitarist.orchard.system.IconRenderer
import io.github.matguitarist.orchard.system.IconPacks

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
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
class InstalledApps(val apps: List<AppEntry>, val readSerials: Set<Long>, val personalSerial: Long)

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
        override fun onPackageRemoved(packageName: String, user: UserHandle) { onChange?.invoke() }
        override fun onPackageAdded(packageName: String, user: UserHandle) { onChange?.invoke() }
        override fun onPackageChanged(packageName: String, user: UserHandle) { onChange?.invoke() }
        override fun onPackagesAvailable(names: Array<out String>, user: UserHandle, replacing: Boolean) { onChange?.invoke() }
        override fun onPackagesUnavailable(names: Array<out String>, user: UserHandle, replacing: Boolean) { onChange?.invoke() }
        override fun onShortcutsChanged(packageName: String, shortcuts: MutableList<ShortcutInfo>, user: UserHandle) { onShortcutsChange?.invoke() }
    }

    init {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
    }

    private val renderer = IconRenderer(context)
    /** The installed icon packs (S-030). */
    val packs = IconPacks(context)

    fun load(chosen: Map<String, Category> = emptyMap(), style: IconStyle = IconStyle(), icons: Map<String, IconChoice> = emptyMap(), systemDark: Boolean = false): InstalledApps {
        val me = android.os.Process.myUserHandle()
        val density = context.resources.displayMetrics.densityDpi
        val iconPx = (context.resources.displayMetrics.density * style.renderDp).toInt()
        val collator = Collator.getInstance()
        val pack = style.pack?.let(packs::load)
        val profiles = launcherApps.profiles.filter { users.isUserRunning(it) && !users.isQuietModeEnabled(it) }
        val apps = profiles
            .flatMap { user ->
                val serial = users.getSerialNumberForUser(user)
                launcherApps.getActivityList(null, user).map { info ->
                    val component = info.componentName.let { "${it.packageName}/${it.className}" }
                    val own = (IconSource.of(component, style, icons) as? IconSource.Chosen)?.choice?.let { packs.load(it.pack)?.drawable(it.drawable) }
                    AppEntry(
                        key = AppKey(info.componentName.flattenToString(), serial),
                        component = info.componentName,
                        user = user,
                        label = info.label.toString(),
                        icon = renderer.render(info.getIcon(density), user, style, iconPx, component, pack, own, systemDark).asImageBitmap(),
                        isWork = user != me,
                        canUninstall = info.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM == 0,
                        category = categories.of(info.componentName.packageName, info.applicationInfo.category, chosen),
                        installedAt = info.firstInstallTime,
                    )
                }
            }
            .filter { it.component.packageName != context.packageName }
            .sortedWith(compareBy(collator) { it.label })
        return InstalledApps(apps, profiles.mapTo(HashSet()) { users.getSerialNumberForUser(it) }, users.getSerialNumberForUser(me))
    }

    /** [app]'s own icon in [style]'s shape, without the pack or its choice: Edit Icon's first row (S-031). */
    fun ownIcon(app: AppEntry, style: IconStyle, systemDark: Boolean): ImageBitmap? {
        val info = launcherApps.getActivityList(app.component.packageName, app.user).firstOrNull { it.componentName == app.component } ?: return null
        val px = (context.resources.displayMetrics.density * style.renderDp).toInt()
        return renderer.render(info.getIcon(context.resources.displayMetrics.densityDpi), app.user, style.copy(pack = null), px, systemDark = systemDark).asImageBitmap()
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
        val density = context.resources.displayMetrics.densityDpi
        val iconPx = (context.resources.displayMetrics.density * 64).toInt()
        val icon = runCatching { launcherApps.getShortcutIconDrawable(info, density)?.toBitmap(iconPx, iconPx)?.asImageBitmap() }.getOrNull()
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

    fun close() = launcherApps.unregisterCallback(callback)

    private companion object {
        const val MENU_SHORTCUTS = 4
    }
}
