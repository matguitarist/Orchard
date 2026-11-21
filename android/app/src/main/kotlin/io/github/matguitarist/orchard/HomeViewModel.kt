package io.github.matguitarist.orchard

import android.app.Application
import android.app.WallpaperManager
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.AppsRepository
import io.github.matguitarist.orchard.data.Prefs
import io.github.matguitarist.orchard.system.HomeRole
import io.github.matguitarist.orchard.system.WallpaperSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Which welcome card shows, if any (S-001). */
enum class WelcomeStep { Home, Glass, Done }

data class HomeState(
    val step: WelcomeStep = WelcomeStep.Done,
    val homeRefused: Boolean = false,
    val wallpaperAccess: Boolean = false,
    /** Orchard's own copy of the wallpaper, or null when access is off: the glass is tinted then. */
    val wallpaper: ImageBitmap? = null,
    val apps: List<AppEntry> = emptyList(),
)

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private val apps = AppsRepository(app)
    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()

    private val colorsListener = WallpaperManager.OnColorsChangedListener { _, _ -> loadWallpaper() }

    init {
        WallpaperManager.getInstance(app).addOnColorsChangedListener(colorsListener, Handler(Looper.getMainLooper()))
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

    fun homePressed() = Unit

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

    private fun loadApps() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { apps.load() }
            _state.update { it.copy(apps = list) }
        }
    }

    override fun onCleared() {
        WallpaperManager.getInstance(getApplication()).removeOnColorsChangedListener(colorsListener)
        apps.close()
    }
}
