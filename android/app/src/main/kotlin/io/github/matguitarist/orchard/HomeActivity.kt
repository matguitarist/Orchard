package io.github.matguitarist.orchard

import io.github.matguitarist.androidlib.shell.AppLock

import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import android.Manifest
import android.content.ContentUris
import android.provider.AlarmClock
import android.provider.CalendarContract
import io.github.matguitarist.orchard.data.BuiltInWidget
import androidx.activity.viewModels
import androidx.activity.OnBackPressedCallback
import android.widget.Toast
import io.github.matguitarist.orchard.system.GestureNavContract
import io.github.matguitarist.orchard.system.HomeRole
import io.github.matguitarist.orchard.system.BadgeListener
import io.github.matguitarist.orchard.system.WallpaperSource
import io.github.matguitarist.orchard.system.WidgetChoice
import io.github.matguitarist.orchard.data.WidgetSize
import io.github.matguitarist.orchard.ui.OrchardRoot

/** The Home Screen. Android brings it back with the Home button, so it never finishes itself. */
class HomeActivity : ComponentActivity() {
    private val model: HomeViewModel by viewModels()

    private val roleRequest = registerForActivityResult(StartActivityForResult()) {
        model.homeRoleAnswered()
    }
    private val wallpaperAccessRequest = registerForActivityResult(StartActivityForResult()) {
        model.wallpaperAccessAnswered()
    }

    /** A widget on its way from the gallery to a page (S-021): bound, then configured, then placed. */
    private class PendingWidget(val id: Int, val info: AppWidgetProviderInfo, val size: WidgetSize, val page: Int)
    private var pendingWidget: PendingWidget? = null
    private val bindWidget = registerForActivityResult(StartActivityForResult()) { result ->
        val p = pendingWidget ?: return@registerForActivityResult
        if (result.resultCode == RESULT_OK) configureWidget(p) else cancelWidget(p)
    }

    private fun addWidget(choice: WidgetChoice, size: WidgetSize, page: Int) {
        choice.builtIn?.let { return model.placeBuiltIn(it, size, page) }
        val info = choice.info ?: return
        val p = PendingWidget(model.widgets.allocate(), info, size, page)
        pendingWidget = p
        if (model.widgets.bind(p.id, p.info)) configureWidget(p) else bindWidget.launch(model.widgets.bindIntent(p.id, p.info))
    }

    /** Export Layout and Import Layout (S-044): Android's own file pickers. */
    private val exportLayout = registerForActivityResult(CreateDocument("application/json")) { uri -> uri?.let(model::exportLayout) }
    private val importLayout = registerForActivityResult(OpenDocument()) { uri -> uri?.let(model::importLayout) }
    /** Weekly Back Up's folder (S-051). */
    private val chooseBackupFolder = registerForActivityResult(OpenDocumentTree()) { uri -> uri?.let(model::chooseBackupFolder) }
    /** Photo picker for Customize › Wallpaper and the built-in Photos widget. */
    private val pickWallpaper = registerForActivityResult(PickVisualMedia()) { uri -> uri?.let(model::previewWallpaper) }
    private val pickWidgetPhoto = registerForActivityResult(PickVisualMedia()) { uri -> uri?.let(model::setWidgetPhoto) }

    private val calendarAccess = registerForActivityResult(RequestPermission()) { model.calendar.refresh() }

    /** Search's contacts (S-049); Search reads them again when Orchard resumes. */
    private val contactsAccess = registerForActivityResult(RequestPermission()) {}

    /** A tap on one of Orchard's widgets (S-025, S-026): its app, as on iOS; the calendar asks for access first. */
    private fun openBuiltIn(widget: BuiltInWidget) {
        val intent = when (widget) {
            BuiltInWidget.Clock -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            BuiltInWidget.Calendar -> {
                if (!model.calendar.hasAccess()) return calendarAccess.launch(Manifest.permission.READ_CALENDAR)
                val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()
                Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(uri, System.currentTimeMillis()))
            }
            BuiltInWidget.Battery -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
            BuiltInWidget.Photos -> {
                pickWidgetPhoto.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                return
            }
        }
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            // No clock or calendar app: the widget stays as it is.
        }
    }

    private fun configureWidget(p: PendingWidget) {
        if (!model.widgets.needsConfigure(p.info)) return placeWidget(p)
        try {
            model.widgets.configure(this, p.id, CONFIGURE_WIDGET)
        } catch (e: ActivityNotFoundException) {
            cancelWidget(p)
        } catch (e: SecurityException) {
            cancelWidget(p)
        }
    }

    @Deprecated("AppWidgetHost's configure screen answers here only")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != CONFIGURE_WIDGET) return super.onActivityResult(requestCode, resultCode, data)
        val p = pendingWidget ?: return
        if (resultCode == RESULT_OK) placeWidget(p) else cancelWidget(p)
    }

    private fun placeWidget(p: PendingWidget) {
        pendingWidget = null
        model.placeWidget(p.id, p.info, p.size, p.page)
    }

    /** Refused or cancelled: the id goes back, and nothing is placed. */
    private fun cancelWidget(p: PendingWidget) {
        pendingWidget = null
        model.widgets.delete(p.id)
    }

    /** Asks for biometrics (or screen lock) before locking, unlocking, or opening a locked app. */
    private fun authenticate(title: String, subtitle: String?, onSuccess: () -> Unit) {
        if (!AppLock.canAuthenticate(this)) {
            Toast.makeText(this, getString(R.string.app_lock_unavailable), Toast.LENGTH_SHORT).show()
            return
        }
        AppLock.authenticate(this, title, subtitle, onSuccess)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // The macrobenchmarks measure each style (S-064): only the benchmark copy reads this.
        if (BuildConfig.BENCHMARK) intent.getStringExtra(EXTRA_BENCHMARK_STYLE)?.let { model.benchmarkInStyle(io.github.matguitarist.orchard.data.HomeStyle.fromId(it)) }
        // Back on the Home Screen does nothing, as on iOS.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })
        setContent {
            OrchardRoot(
                model = model,
                onSetHome = { HomeRole.requestIntent(this)?.let(roleRequest::launch) ?: model.homeRoleAnswered() },
                onAllowWallpaper = { wallpaperAccessRequest.launch(WallpaperSource.accessIntent(this)) },
                onExportLayout = { exportLayout.launch(getString(R.string.backup_file_name, java.time.LocalDate.now().toString())) },
                onChooseBackupFolder = { chooseBackupFolder.launch(null) },
                onImportLayout = { importLayout.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                onAllowBadges = { startActivity(BadgeListener.accessIntent(this)) },
                onDoubleTapLock = { startActivity(io.github.matguitarist.orchard.system.LockService.settingsIntent()) },
                onHomeSettings = { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) },
                onAddWidget = ::addWidget,
                onOpenBuiltIn = ::openBuiltIn,
                onAskContacts = { if (model.shouldAskContacts()) contactsAccess.launch(Manifest.permission.READ_CONTACTS) },
                onPickWallpaper = { pickWallpaper.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
                onSystemWallpaper = { runCatching { startActivity(WallpaperSource.systemPickerIntent()) } },
                onAuthenticate = ::authenticate,
            )
        }
    }

    /** Stopped since Orchard last showed: an app or the lock screen was in front. */
    private var away = false

    override fun onResume() {
        super.onResume()
        away = false
        model.refresh()
    }

    override fun onStart() {
        super.onStart()
        model.widgets.startListening()
    }

    override fun onStop() {
        super.onStop()
        model.widgets.stopListening()
        model.backUpIfDue()
        away = true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Swiping home from an app: answer with the app's icon, so its window shrinks into it (S-009).
        GestureNavContract.from(intent)?.let(model::swipedHome)
        // From an app, Home comes back to the page you left; on the Home Screen, it goes to the first page.
        // Android pauses Orchard before delivering the intent even when it's in front, so "away" means stopped.
        if (away) model.cameHome() else model.homePressed()
    }

    private companion object {
        const val CONFIGURE_WIDGET = 41
    }
}

/** The style the benchmark copy starts in: "ios" or "oneui". */
private const val EXTRA_BENCHMARK_STYLE = "io.github.matguitarist.orchard.BENCHMARK_STYLE"
