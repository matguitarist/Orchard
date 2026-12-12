package io.github.matguitarist.orchard

import io.github.matguitarist.androidlib.shell.AppLanguage
import io.github.matguitarist.androidlib.shell.BackupFolder

import io.github.matguitarist.orchard.system.onGpu
import android.app.Application
import android.app.LocaleManager
import android.app.WallpaperManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.LocaleList
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.UserManager
import android.util.Log
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.orchard.data.AppsRepository
import io.github.matguitarist.androidlib.shell.AutoBackup
import io.github.matguitarist.orchard.data.BuiltInWidget
import io.github.matguitarist.orchard.data.Category
import io.github.matguitarist.orchard.data.CategoryChoices
import io.github.matguitarist.orchard.data.FolderKey
import io.github.matguitarist.androidlib.glass.GlassStrength
import io.github.matguitarist.orchard.data.HomeLayout
import io.github.matguitarist.orchard.data.IconChoice
import io.github.matguitarist.orchard.data.IconChoices
import io.github.matguitarist.orchard.data.IconStyle
import io.github.matguitarist.orchard.data.ItemKey
import io.github.matguitarist.orchard.data.LaunchLog
import io.github.matguitarist.orchard.data.LayoutBackup
import io.github.matguitarist.orchard.data.LayoutPlanner
import io.github.matguitarist.orchard.data.LayoutStore
import io.github.matguitarist.orchard.data.NewApps
import io.github.matguitarist.orchard.data.PinInbox
import io.github.matguitarist.orchard.data.Place
import io.github.matguitarist.orchard.data.Prefs
import io.github.matguitarist.orchard.data.Profile
import io.github.matguitarist.orchard.data.Profiles
import io.github.matguitarist.orchard.data.ShortcutEntry
import io.github.matguitarist.orchard.data.ShortcutKey
import io.github.matguitarist.orchard.data.SmartRotate
import io.github.matguitarist.orchard.data.TintMath
import io.github.matguitarist.orchard.data.Today
import io.github.matguitarist.orchard.data.Widget
import io.github.matguitarist.orchard.data.WidgetCleanup
import io.github.matguitarist.orchard.data.WidgetKey
import io.github.matguitarist.orchard.data.WidgetSize
import io.github.matguitarist.orchard.data.componentId
import io.github.matguitarist.orchard.system.BadgeListener
import io.github.matguitarist.orchard.system.CalendarSource
import io.github.matguitarist.orchard.system.ContactsSource
import io.github.matguitarist.orchard.system.DockDefaults
import io.github.matguitarist.orchard.system.GestureNavContract
import io.github.matguitarist.orchard.system.HomeRole
import io.github.matguitarist.orchard.system.IconPack
import io.github.matguitarist.orchard.system.LayoutFiles
import io.github.matguitarist.orchard.system.WallpaperSource
import io.github.matguitarist.orchard.system.WidgetApp
import io.github.matguitarist.orchard.system.WidgetChoice
import io.github.matguitarist.orchard.system.WidgetHost
import io.github.matguitarist.orchard.ui.IconLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Holds the Home Screen's state ([HomeState]) and saves what changes. Every change to the layout goes through
 * [change], which writes layout.db when the layout really moved.
 */
class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val context: Application get() = getApplication()
    private val prefs = Prefs(app)
    private val apps = AppsRepository(app)
    private val store = LayoutStore(app)
    private val launchLog = LaunchLog(app)
    private val categoryChoices = CategoryChoices(app)
    private val iconChoices = IconChoices(app)
    private val files = LayoutFiles(app)
    private val autoBackup = AutoBackup("Orchard")
    private val backupFolder = BackupFolder(app, autoBackup)
    /** The Android widgets on the pages (S-021). */
    val widgets = WidgetHost(app)
    /** Today's events for the Calendar widget (S-026); reads nothing until the person allows it. */
    val calendar = CalendarSource(app, viewModelScope)
    /** Where each icon is on screen; the Home Screen keeps it current (S-009). */
    val icons = IconLocator()

    private val loading = Mutex()
    /** Every read and write of layout.db, one at a time and in order. */
    private val disk = Dispatchers.IO.limitedParallelism(1)
    private var layoutLoaded = false
    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()
    private val layout: HomeLayout get() = _state.value.layout

    /** The phone's dark theme: icons in the Auto appearance follow it (S-032). */
    private var systemDark = (app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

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
        _state.update { it.copy(powerSave = power.isPowerSaveMode, iconStyle = prefs.iconStyle, glassStrength = prefs.glassStrength, panWallpaper = prefs.panWallpaper, showLabels = prefs.showLabels, newApps = prefs.newApps) }
        loadBackupFolder()
        apps.onChange = { loadApps() }
        apps.onShortcutsChange = { refreshShortcuts() }
        PinInbox.listener = { Handler(Looper.getMainLooper()).post { takePins() } }
        loadApps()
    }

    override fun onCleared() {
        WallpaperManager.getInstance(context).removeOnColorsChangedListener(colorsListener)
        context.unregisterReceiver(powerReceiver)
        apps.close()
        PinInbox.listener = null
        store.close()
        calendar.close()
    }

    // region Showing: welcome, Home button, wallpaper

    /** Orchard shows again: what may have changed while it was away is read again. */
    fun refresh() {
        calendar.refresh()
        smartRotate()
        val access = WallpaperSource.hasAccess()
        val accessChanged = access != _state.value.wallpaperAccess
        _state.update {
            it.copy(wallpaperAccess = access, badgeAccess = BadgeListener.hasAccess(context), lockAccess = io.github.matguitarist.orchard.system.LockService.isOn(context), step = nextStep(), isHome = HomeRole.isHeld(context), language = readLanguage())
        }
        if (accessChanged || (access && _state.value.wallpaper == null)) loadWallpaper()
    }

    fun homeRoleAnswered() {
        val held = HomeRole.isHeld(context)
        if (held) prefs.homeAsked = true
        _state.update { it.copy(homeRefused = !held, step = nextStep()) }
    }

    fun wallpaperAccessAnswered() {
        prefs.glassAsked = true
        refresh()
    }

    fun skipGlass() = wallpaperAccessAnswered()

    private fun nextStep(): WelcomeStep = when {
        BuildConfig.SKIP_WELCOME -> WelcomeStep.Done
        !HomeRole.isHeld(context) -> WelcomeStep.Home
        !prefs.glassAsked && !WallpaperSource.hasAccess() -> WelcomeStep.Glass
        else -> WelcomeStep.Done
    }

    /** The Home button closes Settings, Customize, or ends edit mode; otherwise it goes back to the first page. */
    fun homePressed() {
        when {
            _state.value.settings -> closeSettings()
            _state.value.customizing -> closeCustomize()
            _state.value.editing -> finishEditing()
            else -> _state.update { it.copy(homePresses = it.homePresses + 1) }
        }
    }

    /** Back from an app: Settings, Customize, and edit mode end, and the page stays where it was. */
    fun cameHome() {
        if (_state.value.settings) closeSettings()
        if (_state.value.customizing) closeCustomize()
        if (_state.value.editing) finishEditing()
    }

    /**
     * Swiped home from an app (S-009): answer at once with its icon, while the system's animation is still
     * choosing where to go. Nothing to answer when the icon isn't showing; the system then fades the window.
     */
    fun swipedHome(contract: GestureNavContract) {
        val users = context.getSystemService(UserManager::class.java)
        val key = AppKey(contract.component.flattenToString(), users.getSerialNumberForUser(contract.user))
        icons.find(key)?.let(contract::sendEndPosition)
    }

    private fun loadWallpaper() {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) { WallpaperSource.read(context) }
            _state.update { it.copy(wallpaper = bitmap) }
        }
    }

    // endregion
    // region Settings (S-011)

    /** Settings, from the edit menu: edit mode ends first, as picking a menu row does on iOS. */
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
        val s = GlassStrength.step(strength)
        if (s == _state.value.glassStrength) return
        prefs.glassStrength = s
        _state.update { it.copy(glassStrength = s) }
    }

    fun setPanWallpaper(pan: Boolean) {
        prefs.panWallpaper = pan
        _state.update { it.copy(panWallpaper = pan) }
    }

    fun setShowLabels(show: Boolean) {
        prefs.showLabels = show
        _state.update { it.copy(showLabels = show) }
    }

    /** Settings › Home Screen Grid: every page is laid out again on [grid], in the same order. */
    fun setGrid(grid: io.github.matguitarist.orchard.data.Grid) {
        change { LayoutPlanner.regrid(it, grid) }
    }

    /** Android recreates the activity with the new language; the open Settings page stays open. */
    fun setLanguage(language: AppLanguage) {
        val locales = context.getSystemService(LocaleManager::class.java) ?: return
        locales.applicationLocales = if (language == AppLanguage.System) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(language.tag)
        _state.update { it.copy(language = language) }
    }

    private fun readLanguage(): AppLanguage {
        val locales = context.getSystemService(LocaleManager::class.java) ?: return AppLanguage.System
        return AppLanguage.fromTags(locales.applicationLocales.toLanguageTags())
    }

    /** True the first time Search could show contacts and Orchard can't read them yet (S-049); then never again. */
    fun shouldAskContacts(): Boolean {
        if (ContactsSource.hasAccess(context) || prefs.contactsAsked) return false
        prefs.contactsAsked = true
        return true
    }

    // endregion
    // region The layout: edit mode, moves, folders, pages

    /**
     * Applies [transform] to the layout and saves the result when it changed. A null result means the change
     * was refused (a full dock, a widget that would cover another): nothing happens, and false comes back.
     */
    private inline fun change(transform: (HomeLayout) -> HomeLayout?): Boolean {
        val before = layout
        val after = transform(before) ?: return false
        commit(before, after)
        return true
    }

    private fun commit(before: HomeLayout, after: HomeLayout) {
        if (after == before) return
        _state.update { it.copy(layout = after) }
        save(after)
    }

    private fun save(layout: HomeLayout) {
        viewModelScope.launch(disk) { store.save(layout) }
    }

    fun startEditing() = _state.update { it.copy(editing = true) }

    /** Ends edit mode: pages left empty go, and the layout is saved. */
    fun finishEditing() {
        val compact = LayoutPlanner.compact(layout)
        _state.update { it.copy(editing = false, layout = compact) }
        save(compact)
    }

    /** Moves [key] to [target] and saves at once. False when the drop is refused (a full dock). */
    fun move(key: ItemKey, target: Place): Boolean = change { LayoutPlanner.move(it, key, target) }

    /** Drops [app] on an app or a folder (S-012): a folder named after their category, or one more app in it. */
    fun merge(app: AppKey, onto: ItemKey): Boolean = change { LayoutPlanner.mergeIntoFolder(it, app, onto, ::categoryOf) }

    /** Several apps carried together (S-057): [lead] lands on [target], [others] after it. False when refused. */
    fun moveGroup(lead: ItemKey, others: List<AppKey>, target: Place): Boolean = change { LayoutPlanner.moveGroup(it, lead, others, target) }

    /** Several apps dropped together on an app or a folder (S-057). */
    fun mergeGroup(apps: List<AppKey>, onto: ItemKey): Boolean = change { LayoutPlanner.mergeGroup(it, apps, onto, ::categoryOf) }

    /** Edit Pages (S-020): hides and reorders pages; edit mode goes on. */
    fun arrangePages(order: List<Int>, shown: Set<Int>) {
        change { LayoutPlanner.arrangePages(it, order, shown) }
    }

    fun reorderInFolder(folder: FolderKey, app: AppKey, index: Int) {
        change { LayoutPlanner.reorderInFolder(it, folder, app, index) }
    }

    fun renameFolder(folder: FolderKey, name: String) {
        change { LayoutPlanner.renameFolder(it, folder, name) }
    }

    /** "Remove from Home Screen" (S-008): off the pages, still installed. Saved at once. */
    fun removeFromHome(app: AppKey) {
        change { LayoutPlanner.removeFromHome(it, app) }
    }

    /** The App Library menu's Add to Home Screen (S-058). */
    fun addToHome(app: AppKey) {
        change { LayoutPlanner.addToHome(it, app) }
    }

    /** Hide App and Show App (S-043). */
    fun setHidden(app: AppKey, hidden: Boolean) {
        change { if (hidden) LayoutPlanner.hide(it, app) else LayoutPlanner.unhide(it, app) }
    }

    /** Require or stop requiring biometrics to open [app]. */
    fun setAppLocked(app: AppKey, locked: Boolean) {
        change { LayoutPlanner.setLocked(it, app, locked) }
    }

    /** Customize (S-028): opens on the Home Screen, out of edit mode. */
    fun openCustomize() = _state.update { it.copy(customizing = true, editing = false) }

    fun closeCustomize() = _state.update { it.copy(customizing = false) }

    // endregion
    // region Apps: loading, opening, categories, profiles

    /**
     * Reads the installed apps and brings the layout up to date: the saved one on the first read (or a new
     * one on the very first launch), the one in memory after that. Saves it when it changed.
     */
    private fun loadApps() {
        viewModelScope.launch {
            loading.withLock {
                val style = _state.value.iconStyle
                val (categories, customIcons) = withContext(disk) { categoryChoices.read() to iconChoices.read() }
                // Icon rendering runs on IO so it doesn't serialize behind or block SQLite writes on `disk`.
                val installed = withContext(Dispatchers.IO) { apps.load(categories, style, customIcons, systemDark) }
                val launches = withContext(disk) { launchLog.read() }
                // The private space's apps never go on the pages (S-042).
                val keys = installed.apps.filter { it.profile != Profile.Private }.map { it.key }
                // Read after the apps, so a move made meanwhile is kept.
                val firstLoad = !layoutLoaded
                val saved = if (layoutLoaded) layout else withContext(disk) { store.load() }
                val next = if (saved == null) {
                    val dock = withContext(Dispatchers.IO) { DockDefaults.packages(context) }
                    LayoutPlanner.first(keys, dock, installed.personalSerial)
                } else {
                    LayoutPlanner.reconcile(saved, keys, installed.readSerials, prefs.newApps)
                }
                layoutLoaded = true
                // Apps gone from a profile that was read stop counting; a paused profile's apps keep theirs.
                val gone = launches.keys.filter { it.userSerial in installed.readSerials } - keys.toSet()
                if (gone.isNotEmpty()) withContext(disk) { launchLog.forget(gone) }
                _state.update {
                    it.copy(
                        layout = next,
                        apps = installed.apps.associateBy { a -> a.key },
                        profiles = Profiles(installed.profiles, installed.personalSerial),
                        launches = launches - gone.toSet(),
                        renderedTint = style.tint,
                    )
                }
                if (next != saved) save(next)
                // Widget ids no page uses (a crash mid-add, a restored layout) go back to the host once per start.
                if (firstLoad) withContext(disk) { WidgetCleanup.stale(widgets.boundIds(), next).forEach(widgets::delete) }
                readShortcuts(installed.readSerials)
            }
            takePins()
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
            cantOpen(app.label, app.key.component, e)
            loadApps()
        } catch (e: SecurityException) {
            cantOpen(app.label, app.key.component, e)
            loadApps()
        }
    }

    private fun cantOpen(label: CharSequence, what: Any, e: Exception) {
        Log.w("Orchard.Launch", "can't open $what", e)
        Toast.makeText(context, context.getString(R.string.app_cant_open, label), Toast.LENGTH_SHORT).show()
    }

    /** "Uninstall" (S-008): Android's own uninstall dialog. When the app goes, the reload takes it off. */
    fun uninstall(app: AppEntry) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.component.packageName, null))
            .putExtra(Intent.EXTRA_USER, app.user)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /** "App Info": opens Android's application details page for [app]. */
    fun openAppInfo(app: AppEntry) {
        val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.component.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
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

    /** Pauses or turns on the work profile, locks or unlocks the private space (S-042). */
    fun setProfileLocked(kind: Profile, locked: Boolean) {
        val serial = _state.value.profiles.serialOf(kind) ?: return
        viewModelScope.launch(Dispatchers.IO) { apps.setLocked(serial, locked) }
    }

    // endregion
    // region Icons (M4)

    fun iconPacks(): List<IconPack> = apps.packs.installed()

    /** Edit Icon (S-031): the icons [pack] offers for [app], its own suggestion first. Reads the pack, so off the main thread. */
    fun iconsIn(pack: String, app: AppEntry): List<String> = apps.packs.drawableNames(pack, apps.packs.suggestion(pack, app.componentId))

    fun iconPreview(pack: String, name: String, px: Int): ImageBitmap? = apps.packs.preview(pack, name, px)

    fun iconChoiceOf(app: AppEntry): IconChoice? = iconChoices.read()[app.componentId]

    fun ownIcon(app: AppEntry): ImageBitmap? = apps.ownIcon(app, _state.value.iconStyle, systemDark)

    /** The wallpaper's main color, at full brightness, for Tinted. */
    fun wallpaperTint(): Int? = WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        ?.primaryColor?.toArgb()?.let(TintMath::normalized)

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

    // endregion
    // region Shortcuts (S-018)

    /** Fills in the pinned shortcuts; one its app took back (removed or disabled) leaves the page. */
    private suspend fun readShortcuts(readSerials: Set<Long>? = null) {
        val keys = layout.items.mapNotNull { it.key as? ShortcutKey }
        val (pinned, canRead) = withContext(disk) { apps.pinned(keys) to apps.canReadShortcuts() }
        _state.update { it.copy(shortcuts = pinned) }
        if (!canRead) return
        val serials = readSerials ?: _state.value.apps.keys.mapTo(HashSet()) { it.userSerial }
        val gone = keys.filter { it.userSerial in serials && it !in pinned }
        if (gone.isNotEmpty()) change { l -> gone.fold(l) { acc, k -> LayoutPlanner.remove(acc, k) } }
    }

    private fun refreshShortcuts() {
        viewModelScope.launch { loading.withLock { readShortcuts() } }
    }

    /** Places the shortcuts accepted in PinShortcutActivity, once the layout is read. */
    private fun takePins() {
        viewModelScope.launch {
            loading.withLock {
                if (!layoutLoaded) return@withLock
                val keys = withContext(disk) { PinInbox.drain(context) }
                if (keys.isEmpty()) return@withLock
                change { l -> keys.fold(l) { acc, k -> LayoutPlanner.addShortcut(acc, k) } }
                readShortcuts()
            }
        }
    }

    /** [app]'s shortcuts for its long-press menu. Reads LauncherApps: call it off the main thread. */
    fun shortcutsOf(app: AppEntry): List<ShortcutEntry> = apps.shortcutsOf(app)
    fun allShortcuts(): List<android.content.pm.ShortcutInfo> = apps.allShortcuts()
    fun shortcutEntry(info: android.content.pm.ShortcutInfo): ShortcutEntry = apps.entry(info)

    fun openShortcut(shortcut: ShortcutEntry, bounds: Rect?, options: Bundle?) {
        try {
            apps.launchShortcut(shortcut, bounds, options)
        } catch (e: RuntimeException) {
            // Gone or disabled since the menu opened (ActivityNotFoundException, IllegalStateException).
            cantOpen(shortcut.label, shortcut.key, e)
        }
    }

    /** The "–" on a pinned shortcut: off the page, and Orchard stops pinning it. */
    fun removeShortcut(key: ShortcutKey) {
        change { LayoutPlanner.remove(it, key) }
        viewModelScope.launch(disk) { apps.unpin(key) }
    }

    // endregion
    // region Widgets (S-021 to S-027, S-048)

    /** The widget gallery's apps, with the Home Screen's labels and icons. Off the main thread. */
    fun widgetGallery(cellWidth: Float, cellHeight: Float): List<WidgetApp> {
        val byPkgUser = _state.value.apps.values.associateBy { it.component.packageName to it.user }
        return listOf(orchardWidgets()) + widgets.gallery(cellWidth, cellHeight) { pkg, user ->
            byPkgUser[pkg to user]?.let { it.label to it.icon }
        }
    }

    /** Orchard's own widgets come first in the gallery (S-025). */
    private fun orchardWidgets(): WidgetApp {
        val icon = runCatching { context.packageManager.getApplicationIcon(context.packageName).onGpu() }.getOrNull()
        fun choice(widget: BuiltInWidget, name: Int, description: Int) =
            WidgetChoice(null, context.getString(name), context.getString(description), widget.sizes, widget)
        val choices = listOf(
            choice(BuiltInWidget.Clock, R.string.widget_clock, R.string.widget_clock_description),
            choice(BuiltInWidget.Calendar, R.string.widget_calendar, R.string.widget_calendar_description),
            choice(BuiltInWidget.Battery, R.string.widget_battery, R.string.widget_battery_description),
        )
        return WidgetApp(context.packageName, Process.myUserHandle(), context.getString(R.string.app_name), icon, choices)
    }

    /** One of Orchard's own widgets goes on [page] like any other; it needs no binding. */
    fun placeBuiltIn(widget: BuiltInWidget, size: WidgetSize, page: Int) = place(widget.widget(size), page)

    /** A widget bound (and configured) from the gallery goes on [page], top-left first; edit mode goes on. */
    fun placeWidget(id: Int, info: AppWidgetProviderInfo, size: WidgetSize, page: Int) =
        place(Widget(id, info.provider.flattenToString(), widgets.serialOf(info.profile), size), page)

    private fun place(widget: Widget, page: Int) {
        change { if (page == Today.PAGE) Today.add(it, widget) else LayoutPlanner.addWidget(it, widget, page) }
    }

    /** Resizes a widget and saves. False when it would cover another widget. */
    fun resizeWidget(key: WidgetKey, size: WidgetSize): Boolean = change { LayoutPlanner.resizeWidget(it, key, size) }

    /** A widget dropped on one of its size: they stack. Saved at once. */
    fun stackWidget(key: WidgetKey, onto: WidgetKey): Boolean = change { LayoutPlanner.stackWidget(it, key, onto) }

    fun showInStack(key: WidgetKey, index: Int) {
        change { LayoutPlanner.showInStack(it, key, index) }
    }

    fun unstack(key: WidgetKey) {
        change { LayoutPlanner.unstack(it, key) }
    }

    fun reorderStack(key: WidgetKey, from: Int, to: Int) {
        change { LayoutPlanner.reorderStack(it, key, from, to) }
    }

    fun removeFromStack(key: WidgetKey, index: Int) {
        var gone: Widget? = null
        change {
            val (after, removed) = LayoutPlanner.removeFromStack(it, key, index)
            gone = removed
            after
        }
        gone?.takeIf { it.builtIn == null }?.let { w -> viewModelScope.launch(disk) { widgets.delete(w.appWidgetId) } }
    }

    /** The "–" on a widget (S-023): off its page, and its id back to the host. Saved at once. */
    fun removeWidget(key: WidgetKey) {
        val gone = layout.widgets[key]?.members.orEmpty().filter { it.builtIn == null }.map { it.appWidgetId }
        change { LayoutPlanner.removeWidget(it, key) }
        if (gone.isNotEmpty()) viewModelScope.launch(disk) { gone.forEach(widgets::delete) }
    }

    /** Smart Rotate on or off for a stack (S-048), from its long-press menu. */
    fun setSmartRotate(key: WidgetKey, on: Boolean) {
        change { LayoutPlanner.setSmartRotate(it, key, on) }
        if (on) smartRotate()
    }

    /** Turns the stacks with Smart Rotate on (S-048), each time Orchard shows. */
    private fun smartRotate() {
        if (layout.widgets.values.none { it.smartRotate }) return
        val now = System.currentTimeMillis()
        val nextEvent = calendar.today.value.events.filter { !it.allDay && it.begin > now }.minOfOrNull { it.begin }
        val lastOpened = SmartRotate.lastOpened(_state.value.launches)
        change { SmartRotate.apply(it, nextEvent, lastOpened, now) }
    }

    // endregion
    // region Today View (S-050)

    /** The Today View's "–": the widget leaves, and an Android one gives its host id back. */
    fun removeFromToday(index: Int) {
        change {
            val (after, gone) = Today.remove(it, index)
            gone?.takeIf { w -> w.builtIn == null }?.let { w -> viewModelScope.launch(disk) { widgets.delete(w.appWidgetId) } }
            after
        }
    }

    fun moveInToday(from: Int, to: Int) {
        change { Today.move(it, from, to) }
    }

    // endregion
    // region Export and import (S-044)

    /** Export Layout: the pages, dock, folders, widgets and look, as JSON, to the file the owner picked. */
    fun exportLayout(uri: Uri) {
        viewModelScope.launch {
            val ok = files.write(uri, encodedLayout())
            _state.update { it.copy(backup = if (ok) BackupResult.Exported else BackupResult.Failed) }
        }
    }

    private fun encodedLayout(): String {
        val s = _state.value
        return LayoutBackup.encode(
            s.layout,
            LayoutBackup.Appearance(s.iconStyle, s.glassStrength, prefs.newApps, s.panWallpaper, s.showLabels),
            refOf = { key -> LayoutBackup.AppRef(key.component, s.profiles.kindOf(key.userSerial), s.apps[key]?.label ?: key.packageName) },
            profileOf = s.profiles::kindOf,
        )
    }

    // endregion
    // region Weekly Back Up (S-051)

    /** The owner picked a folder: keep access to it and make the first copy now. */
    fun chooseBackupFolder(tree: Uri) {
        prefs.backupFolder?.let { old -> if (old != tree.toString()) backupFolder.release(Uri.parse(old)) }
        runCatching { backupFolder.keep(tree) }.onFailure {
            _state.update { it.copy(backupFailed = true) }
            return
        }
        prefs.backupFolder = tree.toString()
        prefs.lastBackup = null
        viewModelScope.launch {
            _state.update { it.copy(backupFolder = backupFolder.name(tree) ?: "", lastBackup = null, backupFailed = false) }
            backUp(force = true)
        }
    }

    fun stopWeeklyBackup() {
        prefs.backupFolder?.let { backupFolder.release(Uri.parse(it)) }
        prefs.backupFolder = null
        prefs.lastBackup = null
        _state.update { it.copy(backupFolder = null, lastBackup = null, backupFailed = false) }
    }

    /** Orchard went to the background: a copy, if one is due. */
    fun backUpIfDue() {
        viewModelScope.launch { backUp(force = false) }
    }

    private suspend fun backUp(force: Boolean) {
        val tree = prefs.backupFolder?.let(Uri::parse) ?: return
        val today = java.time.LocalDate.now()
        if (!force && !autoBackup.due(prefs.lastBackup, today)) return
        // Never a copy of a layout that hasn't loaded yet: it would push a good copy out.
        val s = _state.value
        if (s.apps.isEmpty() || s.layout.items.isEmpty()) return
        val ok = backupFolder.save(tree, context.getString(R.string.backup_file_name, today.toString()), encodedLayout())
        if (ok) prefs.lastBackup = today
        _state.update { it.copy(lastBackup = prefs.lastBackup, backupFailed = !ok) }
    }

    private fun loadBackupFolder() {
        val tree = prefs.backupFolder?.let(Uri::parse) ?: return
        viewModelScope.launch {
            _state.update { it.copy(backupFolder = backupFolder.name(tree) ?: "", lastBackup = prefs.lastBackup) }
        }
    }

    /**
     * Import Layout: replaces the Home Screen with the file's, matching its apps to this phone's. Apps
     * that aren't here are skipped and named; Android widgets are bound again when Android allows it.
     */
    fun importLayout(uri: Uri) {
        viewModelScope.launch {
            val decoded = files.read(uri)?.let { runCatching { LayoutBackup.decode(it) }.getOrNull() }
            if (decoded == null) {
                _state.update { it.copy(backup = BackupResult.Failed) }
                return@launch
            }
            val newApps = decoded.appearance.newApps
            loading.withLock {
                val s = _state.value
                val installed = s.apps.values.filter { it.profile != Profile.Private }.map { it.key }
                val restored = LayoutBackup.restore(decoded, installed, s.profiles::importSerialOf, newApps)
                val (imported, lost) = withContext(disk) { bindImported(restored, s.layout) }
                commit(s.layout, imported)
                prefs.newApps = newApps
                _state.update { it.copy(newApps = newApps, backup = BackupResult.Imported(restored.missing, lost)) }
            }
            setGlassStrength(decoded.appearance.glassStrength)
            setPanWallpaper(decoded.appearance.panWallpaper)
            setShowLabels(decoded.appearance.showLabels)
            setIconStyle(decoded.appearance.iconStyle)
            readShortcuts()
        }
    }

    /**
     * Binds the imported layout's Android widgets, on the pages and in the Today View, and lets go of the
     * [replaced] layout's. Returns the layout and how many widgets couldn't be bound.
     */
    private fun bindImported(restored: LayoutBackup.Restored, replaced: HomeLayout): Pair<HomeLayout, Int> {
        var (rebound, lost) = LayoutBackup.rebind(restored.layout, restored.widgetsToBind) { widgets.rebind(it.provider, it.userSerial) }
        rebound.today?.let { list ->
            val bound = list.mapNotNull { w -> if (w.builtIn != null) w else widgets.rebind(w.provider, w.userSerial)?.let { w.copy(appWidgetId = it) } }
            lost += list.size - bound.size
            rebound = rebound.copy(today = bound)
        }
        replaced.today.orEmpty().filter { it.builtIn == null }.forEach { widgets.delete(it.appWidgetId) }
        replaced.widgets.values.flatMap { it.members }.filter { it.builtIn == null }.forEach { widgets.delete(it.appWidgetId) }
        return rebound to lost
    }

    fun clearBackupResult() = _state.update { it.copy(backup = null) }

    // endregion
}
