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
    val component: ComponentName,
    val user: UserHandle,
    val label: String,
    val icon: ImageBitmap,
    val isWork: Boolean,
) {
    val key: String get() = component.flattenToShortString() + "#" + user.hashCode()
}

/** Every app that can be opened, in every profile, from LauncherApps. */
class AppsRepository(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    var onChange: (() -> Unit)? = null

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

    fun load(): List<AppEntry> {
        val me = android.os.Process.myUserHandle()
        val density = context.resources.displayMetrics.densityDpi
        val iconPx = (context.resources.displayMetrics.density * 64).toInt()
        val collator = Collator.getInstance()
        return launcherApps.profiles
            .filter { users.isUserRunning(it) && !users.isQuietModeEnabled(it) }
            .flatMap { user ->
                launcherApps.getActivityList(null, user).map { info ->
                    AppEntry(
                        component = info.componentName,
                        user = user,
                        label = info.label.toString(),
                        icon = info.getBadgedIcon(density).toBitmap(iconPx, iconPx).asImageBitmap(),
                        isWork = user != me,
                    )
                }
            }
            .filter { it.component.packageName != context.packageName }
            .sortedWith(compareBy(collator) { it.label })
    }

    fun launch(app: AppEntry, bounds: Rect?, options: Bundle?) {
        launcherApps.startMainActivity(app.component, app.user, bounds, options)
    }

    fun close() = launcherApps.unregisterCallback(callback)
}
