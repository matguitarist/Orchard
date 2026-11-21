package io.github.matguitarist.orchard.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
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

/** What one read of LauncherApps found, and which profiles it covered. */
class InstalledApps(val apps: List<AppEntry>, val readSerials: Set<Long>, val personalSerial: Long)

/** Every app that can be opened, in every profile, from LauncherApps. */
class AppsRepository(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    var onChange: (() -> Unit)? = null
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
    }

    init {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
    }

    fun load(chosen: Map<String, Category> = emptyMap()): InstalledApps {
        val me = android.os.Process.myUserHandle()
        val density = context.resources.displayMetrics.densityDpi
        val iconPx = (context.resources.displayMetrics.density * 64).toInt()
        val collator = Collator.getInstance()
        val profiles = launcherApps.profiles.filter { users.isUserRunning(it) && !users.isQuietModeEnabled(it) }
        val apps = profiles
            .flatMap { user ->
                val serial = users.getSerialNumberForUser(user)
                launcherApps.getActivityList(null, user).map { info ->
                    AppEntry(
                        key = AppKey(info.componentName.flattenToString(), serial),
                        component = info.componentName,
                        user = user,
                        label = info.label.toString(),
                        icon = info.getBadgedIcon(density).toBitmap(iconPx, iconPx).asImageBitmap(),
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

    fun launch(app: AppEntry, bounds: Rect?, options: Bundle?) {
        launcherApps.startMainActivity(app.component, app.user, bounds, options)
    }

    fun close() = launcherApps.unregisterCallback(callback)
}
