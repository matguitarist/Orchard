package io.github.matguitarist.orchard

import io.github.matguitarist.androidlib.shell.AppLanguage

import androidx.compose.ui.graphics.ImageBitmap
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.androidlib.glass.GlassStrength
import io.github.matguitarist.orchard.data.HomeLayout
import io.github.matguitarist.orchard.data.IconStyle
import io.github.matguitarist.orchard.data.LaunchStats
import io.github.matguitarist.orchard.data.NewApps
import io.github.matguitarist.orchard.data.Profiles
import io.github.matguitarist.orchard.data.ShortcutEntry
import io.github.matguitarist.orchard.data.ShortcutKey

/** What the last export or import of the layout did (S-044). */
sealed interface BackupResult {
    data object Exported : BackupResult
    /** [missing]: the labels of apps this phone doesn't have; [widgetsLost]: Android widgets to add again. */
    data class Imported(val missing: List<String>, val widgetsLost: Int) : BackupResult
    data object Failed : BackupResult
}

/** Which welcome card shows, if any (S-001). */
enum class WelcomeStep { Home, Glass, Done }

/** Everything the screens draw, from [HomeViewModel]. */
data class HomeState(
    val step: WelcomeStep = WelcomeStep.Done,
    val homeRefused: Boolean = false,
    val wallpaperAccess: Boolean = false,
    /** The personal profile, the work profile and the private space (S-042), for the tiles and imports. */
    val profiles: Profiles = Profiles(),
    /** What the last export or import did, for Settings to say (S-044). */
    val backup: BackupResult? = null,
    /** Weekly Back Up (S-051): the folder's name when it's on, the last copy's day, and whether the last try failed. */
    val backupFolder: String? = null,
    val lastBackup: java.time.LocalDate? = null,
    val backupFailed: Boolean = false,
    /** Notification access for the badges (S-041). */
    val badgeAccess: Boolean = false,
    /** Double-tap to lock: Orchard's accessibility switch is on. */
    val lockAccess: Boolean = false,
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
    /** Settings › Show App Names. */
    val showLabels: Boolean = true,
    /** The glass strength, 0 Clear to 1 Tinted (S-037). */
    val glassStrength: Float = GlassStrength.DEFAULT,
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
