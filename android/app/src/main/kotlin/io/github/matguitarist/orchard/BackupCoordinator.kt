package io.github.matguitarist.orchard

import android.app.Application
import android.net.Uri
import io.github.matguitarist.androidlib.shell.AutoBackup
import io.github.matguitarist.androidlib.shell.BackupFolder
import io.github.matguitarist.orchard.data.CategoryChoices
import io.github.matguitarist.orchard.data.HomeLayout
import io.github.matguitarist.orchard.data.IconChoices
import io.github.matguitarist.orchard.data.LayoutBackup
import io.github.matguitarist.orchard.data.Prefs
import io.github.matguitarist.orchard.data.Profile
import io.github.matguitarist.orchard.system.LayoutFiles
import io.github.matguitarist.orchard.system.WidgetHost
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Owns layout export, import, and weekly auto-backups (S-044, S-051) for [HomeViewModel].
 */
internal class BackupCoordinator(
    private val context: Application,
    private val scope: CoroutineScope,
    private val disk: CoroutineDispatcher,
    private val loading: Mutex,
    private val state: MutableStateFlow<HomeState>,
    private val prefs: Prefs,
    private val categoryChoices: CategoryChoices,
    private val iconChoices: IconChoices,
    private val widgets: WidgetHost,
    private val commitLayout: (HomeLayout, HomeLayout) -> Unit,
    private val applyAppearance: (LayoutBackup.Appearance, Boolean) -> Unit,
) {
    private val files = LayoutFiles(context)
    private val autoBackup = AutoBackup("Orchard")
    private val backupFolder = BackupFolder(context, autoBackup)

    /** Export Layout: the pages, dock, folders, widgets, look, and per-app choices as JSON. */
    fun exportLayout(uri: Uri) {
        scope.launch {
            val encoded = withContext(disk) { encodedLayout() }
            val ok = files.write(uri, encoded)
            state.update { it.copy(backup = if (ok) BackupResult.Exported else BackupResult.Failed) }
        }
    }

    /** The owner picked a folder: keep access to it and make the first copy now. */
    fun chooseBackupFolder(tree: Uri) {
        prefs.backupFolder?.let { old -> if (old != tree.toString()) backupFolder.release(Uri.parse(old)) }
        runCatching { backupFolder.keep(tree) }.onFailure {
            state.update { it.copy(backupFailed = true) }
            return
        }
        prefs.backupFolder = tree.toString()
        prefs.lastBackup = null
        scope.launch {
            state.update { it.copy(backupFolder = backupFolder.name(tree) ?: "", lastBackup = null, backupFailed = false) }
            backUp(force = true)
        }
    }

    fun stopWeeklyBackup() {
        prefs.backupFolder?.let { backupFolder.release(Uri.parse(it)) }
        prefs.backupFolder = null
        prefs.lastBackup = null
        state.update { it.copy(backupFolder = null, lastBackup = null, backupFailed = false) }
    }

    /** Orchard went to the background: a copy, if one is due. */
    fun backUpIfDue() {
        scope.launch { backUp(force = false) }
    }

    fun loadBackupFolder() {
        val tree = prefs.backupFolder?.let(Uri::parse) ?: return
        scope.launch {
            state.update { it.copy(backupFolder = backupFolder.name(tree) ?: "", lastBackup = prefs.lastBackup) }
        }
    }

    /**
     * Import Layout: replaces the Home Screen with the file's, matching its apps to this phone's. Apps
     * that aren't here are skipped and named; Android widgets are bound again when Android allows it.
     */
    fun importLayout(uri: Uri) {
        scope.launch {
            val decoded = files.read(uri)?.let { runCatching { LayoutBackup.decode(it) }.getOrNull() }
            if (decoded == null) {
                state.update { it.copy(backup = BackupResult.Failed) }
                return@launch
            }
            val newApps = decoded.appearance.newApps
            var choicesChanged = false
            loading.withLock {
                val s = state.value
                val installed = s.apps.values.filter { it.profile != Profile.Private }.map { it.key }
                val restored = LayoutBackup.restore(decoded, installed, s.profiles::importSerialOf, newApps)
                val (imported, lost) = withContext(disk) {
                    decoded.categories?.let { categoryChoices.replaceAll(it); choicesChanged = true }
                    decoded.iconChoices?.let { iconChoices.replaceAll(it); choicesChanged = true }
                    bindImported(restored, s.layout)
                }
                commitLayout(s.layout, imported)
                prefs.newApps = newApps
                state.update { it.copy(newApps = newApps, backup = BackupResult.Imported(restored.missing, lost)) }
            }
            applyAppearance(decoded.appearance, choicesChanged)
        }
    }

    fun clearBackupResult() = state.update { it.copy(backup = null) }

    private suspend fun backUp(force: Boolean) {
        val tree = prefs.backupFolder?.let(Uri::parse) ?: return
        val today = LocalDate.now()
        if (!force && !autoBackup.due(prefs.lastBackup, today)) return
        // Never a copy of a layout that hasn't loaded yet: it would push a good copy out.
        val s = state.value
        if (s.apps.isEmpty() || s.layout.items.isEmpty()) return
        val encoded = withContext(disk) { encodedLayout() }
        val ok = backupFolder.save(tree, context.getString(R.string.backup_file_name, today.toString()), encoded)
        if (ok) prefs.lastBackup = today
        state.update { it.copy(lastBackup = prefs.lastBackup, backupFailed = !ok) }
    }

    private fun encodedLayout(): String {
        val s = state.value
        return LayoutBackup.encode(
            s.layout,
            LayoutBackup.Appearance(s.iconStyle, s.glassStrength, prefs.newApps, s.panWallpaper, s.showLabels),
            refOf = { key -> LayoutBackup.AppRef(key.component, s.profiles.kindOf(key.userSerial), s.apps[key]?.label ?: key.packageName) },
            profileOf = s.profiles::kindOf,
            categories = categoryChoices.read(),
            iconChoices = iconChoices.read(),
        )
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
}
