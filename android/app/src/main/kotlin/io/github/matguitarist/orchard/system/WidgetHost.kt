package io.github.matguitarist.orchard.system

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import android.util.SizeF
import androidx.compose.ui.graphics.ImageBitmap
import io.github.matguitarist.orchard.data.BuiltInWidget
import io.github.matguitarist.orchard.data.WidgetIds
import io.github.matguitarist.orchard.data.WidgetSize

/**
 * One widget the gallery offers (S-021): an Android provider ([info]) or one of Orchard's own ([builtIn]),
 * its name and description, and the sizes it takes.
 */
class WidgetChoice(
    val info: AppWidgetProviderInfo?,
    val label: String,
    val description: String?,
    val sizes: List<WidgetSize>,
    val builtIn: BuiltInWidget? = null,
) {
    val key: String get() = builtIn?.provider ?: info?.provider?.flattenToString().orEmpty()
}

/** An app that offers widgets, as the gallery lists it. */
class WidgetApp(val packageName: String, val user: UserHandle, val label: String, val icon: ImageBitmap?, val widgets: List<WidgetChoice>)

/**
 * Orchard's AppWidgetHost (S-021): binds the widgets added from the gallery, makes their views, and lets
 * them go. Android keeps the bound ids across restarts; layout.db keeps where each one sits.
 */
class WidgetHost(private val context: Context) : WidgetIds {
    private val manager = AppWidgetManager.getInstance(context)
    private val host = AppWidgetHost(context, HOST_ID)
    private val users = context.getSystemService(UserManager::class.java)

    /**
     * Every Home Screen widget in every profile, by app, A to Z. [cellWidth] and [cellHeight] are a Home
     * cell's pitch in pixels; [appOf] gives an app's label and icon as the Home Screen shows them. Slow: off
     * the main thread.
     */
    fun gallery(cellWidth: Float, cellHeight: Float, appOf: (String, UserHandle) -> Pair<String, ImageBitmap?>?): List<WidgetApp> {
        val density = context.resources.displayMetrics.densityDpi
        return users.userProfiles.flatMap { user -> runCatching { manager.getInstalledProvidersForProfile(user) }.getOrDefault(emptyList()) }
            .filter { it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 }
            .groupBy { it.provider.packageName to it.profile }
            .map { (owner, infos) ->
                val (pkg, user) = owner
                val (label, icon) = appOf(pkg, user) ?: (infos.first().loadLabel(context.packageManager) to
                    runCatching { infos.first().loadIcon(context, density)?.onGpu() }.getOrNull())
                WidgetApp(pkg, user, label, icon, infos.map { choice(it, cellWidth, cellHeight) }.sortedBy { it.label.lowercase() })
            }
            .sortedBy { it.label.lowercase() }
    }

    private fun sizesFor(info: AppWidgetProviderInfo, cellWidth: Float, cellHeight: Float): List<WidgetSize> {
        val columns = if (info.targetCellWidth > 0) info.targetCellWidth else WidgetSize.cells(info.minWidth.toFloat(), cellWidth)
        val rows = if (info.targetCellHeight > 0) info.targetCellHeight else WidgetSize.cells(info.minHeight.toFloat(), cellHeight)
        return WidgetSize.choices(
            columns, rows,
            horizontal = info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0,
            vertical = info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0,
        )
    }

    private fun choice(info: AppWidgetProviderInfo, cellWidth: Float, cellHeight: Float): WidgetChoice {
        val sizes = sizesFor(info, cellWidth, cellHeight)
        val description = runCatching { info.loadDescription(context)?.toString() }.getOrNull()
        return WidgetChoice(info, info.loadLabel(context.packageManager), description, sizes)
    }

    /** The sizes widget [id] can take (S-022), for a Home cell pitch in pixels; its own size alone when its app is gone. */
    fun sizesOf(id: Int, cellWidth: Float, cellHeight: Float): List<WidgetSize> {
        val info = manager.getAppWidgetInfo(id) ?: return emptyList()
        return sizesFor(info, cellWidth, cellHeight)
    }

    /** The picture the widget's app gives for the gallery, or its icon. Off the main thread. */
    fun preview(info: AppWidgetProviderInfo): ImageBitmap? = runCatching {
        val drawable = info.loadPreviewImage(context, 0) ?: info.loadIcon(context, context.resources.displayMetrics.densityDpi)
        // Some apps ship previews several times the screen's size; the gallery never shows one wider than it.
        drawable?.onGpuWithin(context.resources.displayMetrics.widthPixels)
    }.getOrNull()

    fun allocate(): Int = host.allocateAppWidgetId()

    /**
     * A widget from an imported layout (S-044): a new id bound to [provider] in the profile [serial], or null when
     * the app or its widget is gone, or Android wants the owner's say first (they add it again from the gallery).
     */
    fun rebind(provider: String, serial: Long): Int? {
        val user = users.getUserForSerialNumber(serial) ?: return null
        val name = android.content.ComponentName.unflattenFromString(provider) ?: return null
        val info = runCatching { manager.getInstalledProvidersForProfile(user) }.getOrDefault(emptyList()).firstOrNull { it.provider == name } ?: return null
        val id = allocate()
        if (bind(id, info)) return id
        delete(id)
        return null
    }

    /** True when Android lets Orchard bind it without asking; the owner said "always" once, or it's allowed. */
    fun bind(id: Int, info: AppWidgetProviderInfo): Boolean =
        runCatching { manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, Bundle()) }.getOrDefault(false)

    /** Android's own "Allow Orchard to create widgets" dialog. */
    fun bindIntent(id: Int, info: AppWidgetProviderInfo): Intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)

    /** Its configure screen must run before it's placed, unless the app says it's optional. */
    fun needsConfigure(info: AppWidgetProviderInfo): Boolean =
        info.configure != null && info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL == 0

    /** Opens its configure screen; the answer comes to [activity]'s onActivityResult with [requestCode]. */
    fun configure(activity: Activity, id: Int, requestCode: Int) =
        host.startAppWidgetConfigureActivityForResult(activity, id, 0, requestCode, null)

    override fun delete(appWidgetId: Int) = runCatching { host.deleteAppWidgetId(appWidgetId) }.let { }

    /** Every id bound to Orchard's host. */
    fun boundIds(): IntArray = runCatching { host.appWidgetIds }.getOrDefault(IntArray(0))

    fun serialOf(user: UserHandle): Long = users.getSerialNumberForUser(user)

    /** The widget's live view, or null when its app is gone. */
    fun view(context: Context, id: Int): AppWidgetHostView? {
        val info = manager.getAppWidgetInfo(id) ?: return null
        // Android pads a widget for hosts without frames of their own; Orchard's frame is the widget's edge.
        return host.createView(context, id, info).apply { setPadding(0, 0, 0, 0) }
    }

    /** Tells the widget the size it shows at, in dp, once per size. */
    fun resize(view: AppWidgetHostView, width: Float, height: Float) {
        val size = SizeF(width, height)
        if (view.tag == size) return
        view.tag = size
        view.updateAppWidgetSize(Bundle(), listOf(size))
    }

    /** Widgets update only while the Home Screen shows. */
    fun startListening() = runCatching { host.startListening() }.onFailure { Log.w("Orchard.Widgets", "can't listen", it) }.let { }
    fun stopListening() = runCatching { host.stopListening() }.let { }

    private companion object {
        const val HOST_ID = 1024
    }
}
