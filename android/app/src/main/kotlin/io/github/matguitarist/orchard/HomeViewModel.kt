package io.github.matguitarist.orchard

import android.app.Application
import android.app.WallpaperManager
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.graphics.Rect
import android.util.Log
import android.widget.Toast
import android.os.Bundle
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.orchard.data.AppsRepository
import io.github.matguitarist.orchard.data.HomeLayout
import io.github.matguitarist.orchard.data.LayoutPlanner
import io.github.matguitarist.orchard.data.LayoutStore
import io.github.matguitarist.orchard.data.Place
import io.github.matguitarist.orchard.data.Prefs
import io.github.matguitarist.orchard.system.DockDefaults
import io.github.matguitarist.orchard.system.HomeRole
import io.github.matguitarist.orchard.system.WallpaperSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Which welcome card shows, if any (S-001). */
enum class WelcomeStep { Home, Glass, Done }

/** An app placed on a page, at column [x] and row [y]. */
data class PlacedApp(val x: Int, val y: Int, val app: AppEntry)

/** What the Home Screen draws: each page's apps and the dock's, in order. */
data class HomeContent(val pages: List<List<PlacedApp>> = listOf(emptyList()), val dock: List<AppEntry> = emptyList())

data class HomeState(
    val step: WelcomeStep = WelcomeStep.Done,
    val homeRefused: Boolean = false,
    val wallpaperAccess: Boolean = false,
    /** Orchard's own copy of the wallpaper, or null when access is off: the glass is tinted then. */
    val wallpaper: ImageBitmap? = null,
    val home: HomeContent = HomeContent(),
    /** Counts Home button presses while Orchard is showing: each one goes back to the first page, as on iOS. */
    val homePresses: Int = 0,
    /** Battery saver: the glass turns into a tinted platter. */
    val powerSave: Boolean = false,
)

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private val apps = AppsRepository(app)
    private val store = LayoutStore(app)
    private val loading = Mutex()
    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()

    private val colorsListener = WallpaperManager.OnColorsChangedListener { _, _ -> loadWallpaper() }
    private val power = app.getSystemService(PowerManager::class.java)
    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            _state.update { it.copy(powerSave = power.isPowerSaveMode) }
        }
    }

    init {
        WallpaperManager.getInstance(app).addOnColorsChangedListener(colorsListener, Handler(Looper.getMainLooper()))
        app.registerReceiver(powerReceiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED), Context.RECEIVER_NOT_EXPORTED)
        _state.update { it.copy(powerSave = power.isPowerSaveMode) }
        apps.onChange = { loadApps() }
        loadApps()
    }

    fun refresh() {
        val ctx = getApplication<Application>()
        val access = WallpaperSource.hasAccess()
        val accessChanged = access != _state.value.wallpaperAccess
        _state.update { it.copy(wallpaperAccess = access, step = nextStep(ctx)) }
        if (accessChanged || (access && _state.value.wallpaper == null)) loadWallpaper()
    }

    fun homeRoleAnswered() {
        val ctx = getApplication<Application>()
        val held = HomeRole.isHeld(ctx)
        if (held) prefs.homeAsked = true
        _state.update { it.copy(homeRefused = !held, step = nextStep(ctx)) }
    }

    fun wallpaperAccessAnswered() {
        prefs.glassAsked = true
        refresh()
    }

    fun skipGlass() {
        prefs.glassAsked = true
        refresh()
    }

    fun homePressed() = _state.update { it.copy(homePresses = it.homePresses + 1) }

    private fun nextStep(ctx: Application): WelcomeStep = when {
        !HomeRole.isHeld(ctx) -> WelcomeStep.Home
        !prefs.glassAsked && !WallpaperSource.hasAccess() -> WelcomeStep.Glass
        else -> WelcomeStep.Done
    }

    private fun loadWallpaper() {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) { WallpaperSource.read(getApplication()) }
            _state.update { it.copy(wallpaper = bitmap) }
        }
    }

    /**
     * Opens [app], growing out of [bounds]. A paused (suspended) app is handled by Android, which shows
     * its own message. An app disabled or removed since the last load throws: say so instead of crashing.
     */
    fun open(app: AppEntry, bounds: Rect?, options: Bundle?) {
        try {
            apps.launch(app, bounds, options)
        } catch (e: ActivityNotFoundException) {
            cantOpen(app, e)
        } catch (e: SecurityException) {
            cantOpen(app, e)
        }
    }

    private fun cantOpen(app: AppEntry, e: Exception) {
        val ctx = getApplication<Application>()
        Log.w("Orchard.Launch", "can't open ${app.key.component}", e)
        Toast.makeText(ctx, ctx.getString(R.string.app_cant_open, app.label), Toast.LENGTH_SHORT).show()
        loadApps()
    }

    /** Reads the installed apps, brings the saved layout up to date (or makes the first one), and saves it. */
    private fun loadApps() {
        viewModelScope.launch {
            val home = withContext(Dispatchers.IO) {
                loading.withLock {
                    val installed = apps.load()
                    val keys = installed.apps.map { it.key }
                    val saved = store.load()
                    val layout = if (saved == null) {
                        LayoutPlanner.first(keys, DockDefaults.packages(getApplication()), installed.personalSerial)
                    } else {
                        LayoutPlanner.reconcile(saved, keys, installed.readSerials)
                    }
                    if (layout != saved) store.save(layout)
                    content(layout, installed.apps.associateBy { it.key })
                }
            }
            _state.update { it.copy(home = home) }
        }
    }

    /** Apps of a profile that wasn't read (a paused work profile) keep their place but aren't drawn. */
    private fun content(layout: HomeLayout, byKey: Map<AppKey, AppEntry>) = HomeContent(
        pages = (0 until layout.pageCount).map { page ->
            layout.page(page).mapNotNull { item ->
                val cell = item.place as Place.Cell
                byKey[item.app]?.let { PlacedApp(cell.x, cell.y, it) }
            }
        },
        dock = layout.dock.mapNotNull { byKey[it.app] },
    )

    override fun onCleared() {
        WallpaperManager.getInstance(getApplication()).removeOnColorsChangedListener(colorsListener)
        getApplication<Application>().unregisterReceiver(powerReceiver)
        apps.close()
        store.close()
    }
}
