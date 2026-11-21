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
import android.app.LocaleManager
import android.net.Uri
import android.os.LocaleList
import android.os.UserManager
import io.github.matguitarist.orchard.system.GestureNavContract
import io.github.matguitarist.orchard.ui.IconLocator
import io.github.matguitarist.orchard.data.AppLanguage
import android.os.PowerManager
import android.graphics.Rect
import android.util.Log
import android.widget.Toast
import android.os.Bundle
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.orchard.data.AppsRepository
import io.github.matguitarist.orchard.data.Category
import io.github.matguitarist.orchard.data.CategoryChoices
import io.github.matguitarist.orchard.data.IconChoice
import io.github.matguitarist.orchard.data.IconChoices
import io.github.matguitarist.orchard.data.TintMath
import android.content.res.Configuration
import io.github.matguitarist.orchard.data.componentId
import io.github.matguitarist.orchard.data.FolderKey
import io.github.matguitarist.orchard.data.ItemKey
import io.github.matguitarist.orchard.data.HomeLayout
import io.github.matguitarist.orchard.data.LayoutPlanner
import io.github.matguitarist.orchard.data.LayoutStore
import io.github.matguitarist.orchard.data.LaunchLog
import io.github.matguitarist.orchard.data.LaunchStats
import io.github.matguitarist.orchard.data.Place
import io.github.matguitarist.orchard.data.Prefs
import io.github.matguitarist.orchard.data.NewApps
import io.github.matguitarist.orchard.data.PinInbox
import io.github.matguitarist.orchard.data.ShortcutEntry
import io.github.matguitarist.orchard.data.ShortcutKey
import io.github.matguitarist.orchard.system.DockDefaults
import io.github.matguitarist.orchard.system.HomeRole
import io.github.matguitarist.orchard.system.WallpaperSource
import io.github.matguitarist.orchard.system.WidgetApp
import io.github.matguitarist.orchard.system.WidgetHost
import io.github.matguitarist.orchard.data.Widget
import io.github.matguitarist.orchard.data.WidgetSize
import io.github.matguitarist.orchard.data.WidgetKey
import io.github.matguitarist.orchard.data.WidgetCleanup
import io.github.matguitarist.orchard.data.IconStyle
import io.github.matguitarist.orchard.system.IconPack
import io.github.matguitarist.orchard.data.BuiltInWidget
import io.github.matguitarist.orchard.system.WidgetChoice
import io.github.matguitarist.orchard.system.CalendarSource
import io.github.matguitarist.orchard.system.BadgeListener
import io.github.matguitarist.orchard.data.Profile
import io.github.matguitarist.orchard.data.LayoutBackup
import io.github.matguitarist.orchard.data.Profiles
import io.github.matguitarist.orchard.data.Today
import io.github.matguitarist.orchard.system.LayoutFiles
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import android.appwidget.AppWidgetProviderInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** What the last export or import of the layout did (S-044). */
sealed interface BackupResult {
    data object Exported : BackupResult
    /** [missing]: the labels of apps this phone doesn't have; [widgetsLost]: Android widgets to add again. */
    data class Imported(val missing: List<String>, val widgetsLost: Int) : BackupResult
    data object Failed : BackupResult
}

/** Which welcome card shows, if any (S-001). */
enum class WelcomeStep { Home, Glass, Done }

data class HomeState(
    val step: WelcomeStep = WelcomeStep.Done,
    val homeRefused: Boolean = false,
    val wallpaperAccess: Boolean = false,
    /** The personal profile, the work profile and the private space (S-042), for the tiles and imports. */
    val profiles: Profiles = Profiles(),
    /** What the last export or import did, for Settings to say (S-044). */
    val backup: BackupResult? = null,
    /** Notification access for the badges (S-041). */
    val badgeAccess: Boolean = false,
    /** Orchard's own copy of the wallpaper, or null when access is off: the glass is tinted then. */
    val wallpaper: ImageBitmap? = null,
    /** The saved Home Screen (S-003). */
    val layout: HomeLayout = HomeLayout.Empty,
    /** The installed apps by key. An item without one (an app of a paused work profile) isn't drawn. */
    val apps: Map<AppKey, AppEntry> = emptyMap(),
    /** Edit mode (S-007): icons jiggle and can be moved. */
    val editing: Boolean = false,
    /** Counts Home button presses while Orchard is showing: each one goes back to the first page, as on iOS. */
    val homePresses: Int = 0,
    /** Battery saver: the glass turns into a tinted platter. */
    val powerSave: Boolean = false,
    /** Orchard's Settings page is open (S-011). */
    val settings: Boolean = false,
    val isHome: Boolean = true,
    val language: AppLanguage = AppLanguage.System,
    /** Where new apps go (S-019). */
    val newApps: NewApps = NewApps.HomeScreen,
    /** The wallpaper slides with the pages (S-046). */
    val panWallpaper: Boolean = false,
    /** The glass strength, 0 Clear to 1 Tinted (S-037). */
    val glassStrength: Float = io.github.matguitarist.orchard.data.GlassStrength.DEFAULT,
    /** Which apps the owner opens, and when: the App Library's Suggestions (S-015). */
    val launches: Map<AppKey, LaunchStats> = emptyMap(),
    /** The shortcuts pinned to the pages, as their apps describe them now (S-018). */
    val shortcuts: Map<ShortcutKey, ShortcutEntry> = emptyMap(),
    /** How icons are drawn (M4). */
    val iconStyle: IconStyle = IconStyle(),
    /** The tint the icons were last drawn in, for Tinted's live preview (S-033). */
    val renderedTint: Int = IconStyle.DEFAULT_TINT,
    /** The Customize sheet is open (S-028). */
    val customizing: Boolean = false,
)

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private val apps = AppsRepository(app)
    private val store = LayoutStore(app)
    private val launchLog = LaunchLog(app)
    private val categoryChoices = CategoryChoices(app)
    private val iconChoices = IconChoices(app)
    private val files = LayoutFiles(app)
    /** The Android widgets on the pages (S-021). */
    val widgets = WidgetHost(app)
    private val loading = Mutex()
    /** Every read and write of layout.db, one at a time and in order. */
    private val disk = Dispatchers.IO.limitedParallelism(1)
    private var layoutLoaded = false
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
        _state.update { it.copy(powerSave = power.isPowerSaveMode, iconStyle = prefs.iconStyle, glassStrength = prefs.glassStrength, panWallpaper = prefs.panWallpaper) }
        apps.onChange = { loadApps() }
        apps.onShortcutsChange = { refreshShortcuts() }
        PinInbox.listener = { Handler(Looper.getMainLooper()).post { takePins() } }
        loadApps()
    }

    fun refresh() {
        calendar.refresh()
        smartRotate()
        val ctx = getApplication<Application>()
        val access = WallpaperSource.hasAccess()
        val accessChanged = access != _state.value.wallpaperAccess
        _state.update {
            it.copy(wallpaperAccess = access, badgeAccess = BadgeListener.hasAccess(ctx), step = nextStep(ctx), isHome = HomeRole.isHeld(ctx), language = readLanguage())
        }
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

    /** The Home button closes Settings or ends edit mode; otherwise it goes back to the first page. */
    fun homePressed() {
        when {
            _state.value.settings -> closeSettings()
            _state.value.editing -> finishEditing()
            else -> _state.update { it.copy(homePresses = it.homePresses + 1) }
        }
    }

    /** Settings (S-011), from the edit menu: edit mode ends first, as picking a menu row does on iOS. */
    fun openSettings() {
        if (_state.value.editing) finishEditing()
        _state.update { it.copy(settings = true, language = readLanguage(), newApps = prefs.newApps, backup = null) }
    }

    fun closeSettings() = _state.update { it.copy(settings = false) }

    /** Settings › New Apps (S-019): applies to apps installed from now on; the ones on the pages stay. */
    fun setNewApps(newApps: NewApps) {
        prefs.newApps = newApps
        _state.update { it.copy(newApps = newApps) }
    }

    fun setGlassStrength(strength: Float) {
        val s = io.github.matguitarist.orchard.data.GlassStrength.step(strength)
        if (s == _state.value.glassStrength) return
        prefs.glassStrength = s
        _state.update { it.copy(glassStrength = s) }
    }

    fun setPanWallpaper(pan: Boolean) {
        prefs.panWallpaper = pan
        _state.update { it.copy(panWallpaper = pan) }
    }

    /** Android recreates the activity with the new language; the open Settings page stays open. */
    fun setLanguage(language: AppLanguage) {
        val locales = getApplication<Application>().getSystemService(LocaleManager::class.java) ?: return
        locales.applicationLocales = if (language == AppLanguage.System) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(language.tag)
        _state.update { it.copy(language = language) }
    }

    private fun readLanguage(): AppLanguage {
        val locales = getApplication<Application>().getSystemService(LocaleManager::class.java) ?: return AppLanguage.System
        return AppLanguage.fromTags(locales.applicationLocales.toLanguageTags())
    }

    /** Back from an app: Settings and edit mode end, and the page stays where it was. */
    fun cameHome() {
        if (_state.value.settings) closeSettings()
        if (_state.value.editing) finishEditing()
    }

    /** Where each icon is on screen; the Home Screen keeps it current (S-009). */
    val icons = IconLocator()

    /**
     * Swiped home from an app (S-009): answer at once with its icon, while the system's animation is still
     * choosing where to go. Nothing to answer when the icon isn't showing; the system then fades the window.
     */
    fun swipedHome(contract: GestureNavContract) {
        val users = getApplication<Application>().getSystemService(UserManager::class.java)
        val key = AppKey(contract.component.flattenToString(), users.getSerialNumberForUser(contract.user))
        icons.find(key)?.let(contract::sendEndPosition)
    }

    fun startEditing() = _state.update { it.copy(editing = true) }

    /** Ends edit mode: pages left empty go, and the layout is saved. */
    fun finishEditing() {
        val layout = LayoutPlanner.compact(_state.value.layout)
        _state.update { it.copy(editing = false, layout = layout) }
        save(layout)
    }

    /** Moves [key] to [target] and saves at once. False when the drop is refused (a full dock). */
    fun move(key: ItemKey, target: Place): Boolean {
        val current = _state.value.layout
        val moved = LayoutPlanner.move(current, key, target) ?: return false
        commit(current, moved)
        return true
    }

    /** Drops [app] on an app or a folder (S-012): a folder named after their category, or one more app in it. */
    fun merge(app: AppKey, onto: ItemKey): Boolean {
        val current = _state.value.layout
        val merged = LayoutPlanner.mergeIntoFolder(current, app, onto, ::categoryOf) ?: return false
        commit(current, merged)
        return true
    }

    /** Edit Pages (S-020): hides and reorders pages; edit mode goes on. */
    fun arrangePages(order: List<Int>, shown: Set<Int>) {
        val current = _state.value.layout
        commit(current, LayoutPlanner.arrangePages(current, order, shown))
    }

    fun reorderInFolder(folder: FolderKey, app: AppKey, index: Int) {
        val current = _state.value.layout
        commit(current, LayoutPlanner.reorderInFolder(current, folder, app, index))
    }

    fun renameFolder(folder: FolderKey, name: String) {
        val current = _state.value.layout
        commit(current, LayoutPlanner.renameFolder(current, folder, name))
    }

    /** Files every activity of [app]'s package, in every profile, under [category] (S-017). Kept at once. */
    fun chooseCategory(app: AppEntry, category: Category) {
        val pkg = app.component.packageName
        viewModelScope.launch(disk) { categoryChoices.choose(pkg, category) }
        _state.update { s ->
            s.copy(apps = s.apps.mapValues { (_, a) -> if (a.component.packageName == pkg) a.copy(category = category) else a })
        }
    }

    private fun categoryOf(app: AppKey): Category = _state.value.apps[app]?.category ?: Category.Other

    private fun commit(before: HomeLayout, after: HomeLayout) {
        if (after == before) return
        _state.update { it.copy(layout = after) }
        save(after)
    }

    /** "Remove from Home Screen" (S-008): off the pages, still installed. Saved at once. */
    fun removeFromHome(app: AppKey) {
        val layout = LayoutPlanner.removeFromHome(_state.value.layout, app)
        _state.update { it.copy(layout = layout) }
        save(layout)
    }

    /** "Uninstall" (S-008): Android's own uninstall dialog. When the app goes, the reload takes it off. */
    fun uninstall(app: AppEntry) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.component.packageName, null))
            .putExtra(Intent.EXTRA_USER, app.user)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        getApplication<Application>().startActivity(intent)
    }

    private fun save(layout: HomeLayout) {
        viewModelScope.launch(disk) { store.save(layout) }
    }

    private fun nextStep(ctx: Application): WelcomeStep = when {
        BuildConfig.SKIP_WELCOME -> WelcomeStep.Done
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
            val stats = launchLog.record(app.key, _state.value.launches[app.key], System.currentTimeMillis())
            _state.update { it.copy(launches = it.launches + (app.key to stats)) }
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

    /**
     * Reads the installed apps and brings the layout up to date: the saved one on the first read (or a new
     * one on the very first launch), the one in memory after that. Saves it when it changed.
     */
    private fun loadApps() {
        viewModelScope.launch {
            loading.withLock {
                val style = _state.value.iconStyle
                val installed = withContext(disk) { apps.load(categoryChoices.read(), style, iconChoices.read(), systemDark) }
                val launches = withContext(disk) { launchLog.read() }
                // The private space's apps never go on the pages (S-042).
                val keys = installed.apps.filter { it.profile != Profile.Private }.map { it.key }
                // Read after the apps, so a move made meanwhile is kept.
                val firstLoad = !layoutLoaded
                val saved = if (layoutLoaded) _state.value.layout else withContext(disk) { store.load() }
                val layout = if (saved == null) {
                    val dock = withContext(Dispatchers.IO) { DockDefaults.packages(getApplication()) }
                    LayoutPlanner.first(keys, dock, installed.personalSerial)
                } else {
                    LayoutPlanner.reconcile(saved, keys, installed.readSerials, prefs.newApps)
                }
                layoutLoaded = true
                // Apps gone from a profile that was read stop counting; a paused profile's apps keep theirs.
                val gone = launches.keys.filter { it.userSerial in installed.readSerials } - keys.toSet()
                if (gone.isNotEmpty()) withContext(disk) { launchLog.forget(gone) }
                _state.update { it.copy(layout = layout, apps = installed.apps.associateBy { it.key }, profiles = Profiles(installed.profiles, installed.personalSerial), launches = launches - gone.toSet(), renderedTint = style.tint) }
                if (layout != saved) save(layout)
                // Widget ids no page uses (a crash mid-add, a restored layout) go back to the host once per start.
                if (firstLoad) withContext(disk) { WidgetCleanup.stale(widgets.boundIds(), layout).forEach(widgets::delete) }
                readShortcuts(installed.readSerials)
            }
            takePins()
        }
    }

    /** Export Layout (S-044): the pages, dock, folders, widgets and look, as JSON, to the file the owner picked. */
    fun exportLayout(uri: Uri) {
        viewModelScope.launch {
            val s = _state.value
            val json = LayoutBackup.encode(
                s.layout,
                LayoutBackup.Appearance(s.iconStyle, s.glassStrength, prefs.newApps),
                refOf = { key -> LayoutBackup.AppRef(key.component, s.profiles.kindOf(key.userSerial), s.apps[key]?.label ?: key.packageName) },
                profileOf = s.profiles::kindOf,
            )
            val ok = files.write(uri, json)
            _state.update { it.copy(backup = if (ok) BackupResult.Exported else BackupResult.Failed) }
        }
    }

    /**
     * Import Layout (S-044): replaces the Home Screen with the file's, matching its apps to this phone's. Apps
     * that aren't here are skipped and named; Android widgets are bound again when Android allows it.
     */
    fun importLayout(uri: Uri) {
        viewModelScope.launch {
            val text = files.read(uri)
            val decoded = text?.let { runCatching { LayoutBackup.decode(it) }.getOrNull() }
            if (decoded == null) {
                _state.update { it.copy(backup = BackupResult.Failed) }
                return@launch
            }
            loading.withLock {
                val s = _state.value
                val installed = s.apps.values.filter { it.profile != Profile.Private }.map { it.key }
                val restored = LayoutBackup.restore(decoded, installed, s.profiles::importSerialOf, decoded.appearance.newApps)
                val (layout, lost) = withContext(disk) {
                    var (rebound, lostPages) = LayoutBackup.rebind(restored.layout, restored.widgetsToBind) { widgets.rebind(it.provider, it.userSerial) }
                    // The Today View's Android widgets bind the same way (S-050).
                    rebound.today?.let { list ->
                        val bound = list.mapNotNull { w -> if (w.builtIn != null) w else widgets.rebind(w.provider, w.userSerial)?.let { w.copy(appWidgetId = it) } }
                        lostPages += list.size - bound.size
                        rebound = rebound.copy(today = bound)
                    }
                    s.layout.today.orEmpty().filter { it.builtIn == null }.forEach { widgets.delete(it.appWidgetId) }
                    // The replaced layout's Android widgets let go of their ids.
                    s.layout.widgets.values.flatMap { it.members }.filter { it.builtIn == null }.forEach { widgets.delete(it.appWidgetId) }
                    rebound to lostPages
                }
                commit(s.layout, layout)
                prefs.newApps = decoded.appearance.newApps
                _state.update { it.copy(newApps = decoded.appearance.newApps, backup = BackupResult.Imported(restored.missing, lost)) }
            }
            setGlassStrength(decoded.appearance.glassStrength)
            setIconStyle(decoded.appearance.iconStyle)
            readShortcuts()
        }
    }

    fun clearBackupResult() = _state.update { it.copy(backup = null) }

    /** Hide App and Show App (S-043). */
    fun setHidden(app: AppKey, hidden: Boolean) {
        val before = _state.value.layout
        commit(before, if (hidden) LayoutPlanner.hide(before, app) else LayoutPlanner.unhide(before, app))
    }

    /** Pauses or turns on the work profile, locks or unlocks the private space (S-042). */
    fun setProfileLocked(kind: Profile, locked: Boolean) {
        val serial = _state.value.profiles.serialOf(kind) ?: return
        viewModelScope.launch(Dispatchers.IO) { apps.setLocked(serial, locked) }
    }

    /** Customize (S-028): opens on the Home Screen, out of edit mode. */
    fun openCustomize() = _state.update { it.copy(customizing = true, editing = false) }

    fun closeCustomize() = _state.update { it.copy(customizing = false) }

    fun iconPacks(): List<IconPack> = apps.packs.installed()

    /** Edit Icon (S-031): the icons [pack] offers for [app], its own suggestion first. Reads the pack, so off the main thread. */
    fun iconsIn(pack: String, app: AppEntry): List<String> = apps.packs.drawableNames(pack, apps.packs.suggestion(pack, app.componentId))

    fun iconPreview(pack: String, name: String, px: Int): ImageBitmap? = apps.packs.preview(pack, name, px)

    fun iconChoiceOf(app: AppEntry): IconChoice? = iconChoices.read()[app.componentId]

    fun ownIcon(app: AppEntry): ImageBitmap? = apps.ownIcon(app, _state.value.iconStyle, systemDark)

    /** The wallpaper's main color, at full brightness, for Tinted. */
    fun wallpaperTint(): Int? = WallpaperManager.getInstance(getApplication()).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        ?.primaryColor?.toArgb()?.let(TintMath::normalized)

    /** The phone's dark theme: icons in the Auto appearance follow it (S-032). */
    private var systemDark = (app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    fun setSystemDark(dark: Boolean) {
        if (dark == systemDark) return
        val style = _state.value.iconStyle
        val before = style.darkIcons(systemDark)
        systemDark = dark
        if (style.darkIcons(dark) != before) loadApps()
    }

    /** Gives [app] (in every profile) one icon of a pack, or back its own with null; every surface redraws. */
    fun setAppIcon(app: AppEntry, choice: IconChoice?) {
        viewModelScope.launch(disk) {
            iconChoices.choose(app.componentId, choice)
            withContext(Dispatchers.Main) { loadApps() }
        }
    }

    /** A new icon style: saved, and every icon drawn again (S-035 keeps them in step everywhere). */
    fun setIconStyle(style: IconStyle) {
        if (style == _state.value.iconStyle) return
        if (style.pack != _state.value.iconStyle.pack) apps.packs.clear()
        prefs.iconStyle = style
        _state.update { it.copy(iconStyle = style) }
        loadApps()
    }

    /** Fills in the pinned shortcuts; one its app took back (removed or disabled) leaves the page. */
    private suspend fun readShortcuts(readSerials: Set<Long>? = null) {
        val keys = _state.value.layout.items.mapNotNull { it.key as? ShortcutKey }
        val (pinned, canRead) = withContext(disk) { apps.pinned(keys) to apps.canReadShortcuts() }
        _state.update { it.copy(shortcuts = pinned) }
        if (!canRead) return
        val serials = readSerials ?: _state.value.apps.keys.mapTo(HashSet()) { it.userSerial }
        val current = _state.value.layout
        val gone = keys.filter { it.userSerial in serials && it !in pinned }
        if (gone.isNotEmpty()) commit(current, gone.fold(current) { l, k -> LayoutPlanner.remove(l, k) })
    }

    private fun refreshShortcuts() {
        viewModelScope.launch { loading.withLock { readShortcuts() } }
    }

    /** Places the shortcuts accepted in PinShortcutActivity, once the layout is read (S-018). */
    private fun takePins() {
        viewModelScope.launch {
            loading.withLock {
                if (!layoutLoaded) return@withLock
                val keys = withContext(disk) { PinInbox.drain(getApplication()) }
                if (keys.isEmpty()) return@withLock
                val current = _state.value.layout
                commit(current, keys.fold(current) { l, k -> LayoutPlanner.addShortcut(l, k) })
                readShortcuts()
            }
        }
    }

    /** [app]'s shortcuts for its long-press menu (S-018). Reads LauncherApps: call it off the main thread. */
    fun shortcutsOf(app: AppEntry): List<ShortcutEntry> = apps.shortcutsOf(app)

    fun openShortcut(shortcut: ShortcutEntry, bounds: Rect?, options: Bundle?) {
        try {
            apps.launchShortcut(shortcut, bounds, options)
        } catch (e: RuntimeException) {
            // Gone or disabled since the menu opened (ActivityNotFoundException, IllegalStateException).
            val ctx = getApplication<Application>()
            Log.w("Orchard.Launch", "can't open shortcut ${shortcut.key}", e)
            Toast.makeText(ctx, ctx.getString(R.string.app_cant_open, shortcut.label), Toast.LENGTH_SHORT).show()
        }
    }

    /** The widget gallery's apps (S-021), with the Home Screen's labels and icons. Off the main thread. */
    fun widgetGallery(cellWidth: Float, cellHeight: Float): List<WidgetApp> {
        val apps = _state.value.apps.values
        return listOf(orchardWidgets()) + widgets.gallery(cellWidth, cellHeight) { pkg, user ->
            apps.firstOrNull { it.component.packageName == pkg && it.user == user }?.let { it.label to it.icon }
        }
    }

    /** Orchard's own widgets come first in the gallery (S-025). */
    private fun orchardWidgets(): WidgetApp {
        val ctx = getApplication<Application>()
        val icon = runCatching { ctx.packageManager.getApplicationIcon(ctx.packageName).toBitmap().asImageBitmap() }.getOrNull()
        val clock = WidgetChoice(null, ctx.getString(R.string.widget_clock), ctx.getString(R.string.widget_clock_description), BuiltInWidget.Clock.sizes, BuiltInWidget.Clock)
        val calendar = WidgetChoice(null, ctx.getString(R.string.widget_calendar), ctx.getString(R.string.widget_calendar_description), BuiltInWidget.Calendar.sizes, BuiltInWidget.Calendar)
        return WidgetApp(ctx.packageName, android.os.Process.myUserHandle(), ctx.getString(R.string.app_name), icon, listOf(clock, calendar))
    }

    /** One of Orchard's own widgets goes on [page] like any other; it needs no binding. */
    fun placeBuiltIn(widget: BuiltInWidget, size: WidgetSize, page: Int) {
        val current = _state.value.layout
        commit(current, if (page == Today.PAGE) Today.add(current, widget.widget(size)) else LayoutPlanner.addWidget(current, widget.widget(size), page))
    }

    /** The Today View's "–" (S-050): the widget leaves, and an Android one gives its host id back. */
    fun removeFromToday(index: Int) {
        val current = _state.value.layout
        val (after, gone) = Today.remove(current, index)
        gone?.takeIf { it.builtIn == null }?.let { viewModelScope.launch(disk) { widgets.delete(it.appWidgetId) } }
        commit(current, after)
    }

    fun moveInToday(from: Int, to: Int) {
        val current = _state.value.layout
        commit(current, Today.move(current, from, to))
    }

    /** Today's events for the Calendar widget (S-026); reads nothing until the person allows it. */
    val calendar = CalendarSource(app, viewModelScope)

    /** A widget bound (and configured) from the gallery goes on [page], top-left first; edit mode goes on. */
    fun placeWidget(id: Int, info: AppWidgetProviderInfo, size: WidgetSize, page: Int) {
        val current = _state.value.layout
        val widget = Widget(id, info.provider.flattenToString(), widgets.serialOf(info.profile), size)
        commit(current, if (page == Today.PAGE) Today.add(current, widget) else LayoutPlanner.addWidget(current, widget, page))
    }

    /** Resizes a widget (S-022) and saves. False when it would cover another widget. */
    fun resizeWidget(key: WidgetKey, size: WidgetSize): Boolean {
        val current = _state.value.layout
        val resized = LayoutPlanner.resizeWidget(current, key, size) ?: return false
        commit(current, resized)
        return true
    }

    /** A widget dropped on one of its size (S-027): they stack. Saved at once. */
    fun stackWidget(key: WidgetKey, onto: WidgetKey): Boolean {
        val current = _state.value.layout
        commit(current, LayoutPlanner.stackWidget(current, key, onto) ?: return false)
        return true
    }

    fun showInStack(key: WidgetKey, index: Int) {
        val current = _state.value.layout
        commit(current, LayoutPlanner.showInStack(current, key, index))
    }

    /** True the first time Search could show contacts and Orchard can't read them yet (S-049); then never again. */
    fun shouldAskContacts(): Boolean {
        if (io.github.matguitarist.orchard.system.ContactsSource.hasAccess(getApplication()) || prefs.contactsAsked) return false
        prefs.contactsAsked = true
        return true
    }

    /** Smart Rotate on or off for a stack (S-048), from its long-press menu. */
    fun setSmartRotate(key: WidgetKey, on: Boolean) {
        val current = _state.value.layout
        commit(current, LayoutPlanner.setSmartRotate(current, key, on))
        if (on) smartRotate()
    }

    /** Turns the stacks with Smart Rotate on (S-048), each time Orchard shows. */
    private fun smartRotate() {
        val s = _state.value
        if (s.layout.widgets.values.none { it.smartRotate }) return
        val now = System.currentTimeMillis()
        val nextEvent = calendar.today.value.events.filter { !it.allDay && it.begin > now }.minOfOrNull { it.begin }
        val turned = io.github.matguitarist.orchard.data.SmartRotate.apply(s.layout, nextEvent, io.github.matguitarist.orchard.data.SmartRotate.lastOpened(s.launches), now)
        if (turned != s.layout) commit(s.layout, turned)
    }

    fun unstack(key: WidgetKey) {
        val current = _state.value.layout
        commit(current, LayoutPlanner.unstack(current, key) ?: return)
    }

    /** The "–" on a widget (S-023): off its page, and its id back to the host. Saved at once. */
    fun removeWidget(key: WidgetKey) {
        val current = _state.value.layout
        commit(current, WidgetCleanup.remove(current, key, widgets))
    }

    /** The "–" on a pinned shortcut (S-018): off the page, and Orchard stops pinning it. */
    fun removeShortcut(key: ShortcutKey) {
        val current = _state.value.layout
        commit(current, LayoutPlanner.remove(current, key))
        viewModelScope.launch(disk) { apps.unpin(key) }
    }

    override fun onCleared() {
        WallpaperManager.getInstance(getApplication()).removeOnColorsChangedListener(colorsListener)
        getApplication<Application>().unregisterReceiver(powerReceiver)
        apps.close()
        PinInbox.listener = null
        store.close()
        calendar.close()
    }
}
