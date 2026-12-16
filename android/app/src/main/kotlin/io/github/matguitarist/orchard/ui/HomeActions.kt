package io.github.matguitarist.orchard.ui

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Rect
import android.os.Bundle
import androidx.compose.ui.graphics.ImageBitmap
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.orchard.data.BuiltInWidget
import io.github.matguitarist.orchard.data.CalendarToday
import io.github.matguitarist.orchard.data.Category
import io.github.matguitarist.orchard.data.FolderKey
import io.github.matguitarist.orchard.data.IconChoice
import io.github.matguitarist.orchard.data.IconStyle
import io.github.matguitarist.orchard.data.ItemKey
import io.github.matguitarist.orchard.data.Place
import io.github.matguitarist.orchard.data.ShortcutEntry
import io.github.matguitarist.orchard.data.ShortcutKey
import io.github.matguitarist.orchard.data.WidgetKey
import io.github.matguitarist.orchard.data.WidgetSize
import io.github.matguitarist.orchard.system.IconPack
import io.github.matguitarist.orchard.system.WallpaperSource
import io.github.matguitarist.orchard.system.WidgetApp
import io.github.matguitarist.orchard.system.WidgetChoice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What the Home Screen can ask of the rest of the app. */
class HomeActions(
    val open: (AppEntry, Rect, Bundle) -> Unit,
    /** False when the drop is refused (a full dock). */
    val move: (ItemKey, Place) -> Boolean,
    /** Drops an app on an app or a folder (S-012). False when it can't. */
    val merge: (AppKey, ItemKey) -> Boolean,
    val reorderInFolder: (FolderKey, AppKey, Int) -> Unit,
    /** Several apps carried together (S-057): the lead, the others in the order they joined, where it lands. */
    val moveGroup: (ItemKey, List<AppKey>, Place) -> Boolean = { _, _, _ -> false },
    val mergeGroup: (List<AppKey>, ItemKey) -> Boolean = { _, _ -> false },
    val renameFolder: (FolderKey, String) -> Unit,
    /** One UI's folder color (S-062). */
    val recolorFolder: (FolderKey, io.github.matguitarist.orchard.data.FolderColor?) -> Unit = { _, _ -> },
    val startEditing: () -> Unit,
    val finishEditing: () -> Unit,
    /** The remove alert (S-008). */
    val removeFromHome: (AppKey) -> Unit,
    val uninstall: (AppEntry) -> Unit,
    /** Opens Android's App Info page for the app. */
    val appInfo: (AppEntry) -> Unit = {},
    /** The edit menu's Settings row (S-011); null greys it. */
    val openSettings: (() -> Unit)?,
    /** Double-tap to lock: false when Orchard's accessibility switch is off. */
    val lockScreen: () -> Boolean = { false },
    /** Puts an app from the App Library on the first free cell (S-058). */
    val addToHome: (AppKey) -> Unit = {},
    /** Hides an app (true) or shows it again (S-043). */
    val setHidden: (AppKey, Boolean) -> Unit = { _, _ -> },
    /** Requires or stops requiring biometrics to open an app (prompts first). */
    val setAppLocked: (AppEntry, Boolean) -> Unit = { _, _ -> },
    /** Prompts for biometrics before opening a locked app, then runs [onSuccess]. */
    val unlockApp: (AppEntry, () -> Unit) -> Unit = { _, onSuccess -> onSuccess() },
    /** Pauses or turns on the work profile, locks or unlocks the private space (S-042). */
    val setProfileLocked: (io.github.matguitarist.orchard.data.Profile, Boolean) -> Unit = { _, _ -> },
    /** Files an app under another App Library category (S-017). */
    val chooseCategory: (AppEntry, Category) -> Unit = { _, _ -> },
    /** An app's shortcuts for its long-press menu (S-018); reads LauncherApps, so off the main thread. */
    val shortcutsOf: (AppEntry) -> List<ShortcutEntry> = { emptyList() },
    /** Search: every app's shortcuts, read off the main thread, and one with its icon. */
    val allShortcuts: () -> List<android.content.pm.ShortcutInfo> = { emptyList() },
    val shortcutEntry: (android.content.pm.ShortcutInfo) -> ShortcutEntry? = { null },
    val openShortcut: (ShortcutEntry, Rect?, Bundle?) -> Unit = { _, _, _ -> },
    val removeShortcut: (ShortcutKey) -> Unit = {},
    /** Edit Pages (S-020): every page in its new order, and the ones to show. */
    val arrangePages: (List<Int>, Set<Int>) -> Unit = { _, _ -> },
    /** The widget gallery's apps for a cell pitch in pixels (S-021); slow, so off the main thread. */
    val widgetGallery: (Float, Float) -> List<WidgetApp> = { _, _ -> emptyList() },
    val widgetPreview: (AppWidgetProviderInfo) -> ImageBitmap? = { null },
    /** Binds a widget, runs its configure screen, then puts it on a page. */
    val addWidget: (WidgetChoice, WidgetSize, Int) -> Unit = { _, _, _ -> },
    val widgetView: (Context, Int) -> AppWidgetHostView? = { _, _ -> null },
    /** Tells a widget's view its size in dp. */
    val resizeWidget: (AppWidgetHostView, Float, Float) -> Unit = { _, _, _ -> },
    /** The sizes a widget can take (S-022), by its appWidgetId, for a cell pitch in pixels. */
    val widgetSizes: (Int, Float, Float) -> List<WidgetSize> = { _, _, _ -> emptyList() },
    val setSmartRotate: (WidgetKey, Boolean) -> Unit = { _, _ -> },
    /** The Today View's "–" and its reordering (S-050). */
    val removeFromToday: (Int) -> Unit = {},
    val moveInToday: (Int, Int) -> Unit = { _, _ -> },
    /** Asks for the contacts once, the first time a search could show them (S-049). */
    val askContacts: () -> Unit = {},
    /** Resizes a widget on its page; false when it would cover another widget. */
    val setWidgetSize: (WidgetKey, WidgetSize) -> Boolean = { _, _ -> false },
    /** The remove alert's Remove, for a widget (S-023). */
    val removeWidget: (WidgetKey) -> Unit = {},
    /** Today's events for the Calendar widget (S-026). */
    val calendar: StateFlow<CalendarToday> = MutableStateFlow(CalendarToday.NoAccess),
    /** A tap on one of Orchard's widgets: opens its app, or asks for calendar access. */
    val openBuiltIn: (BuiltInWidget) -> Unit = {},
    /** Drops a widget on one of its size (S-027); false when they can't stack. */
    val stackWidget: (WidgetKey, WidgetKey) -> Boolean = { _, _ -> false },
    /** A stack settled on another of its widgets. */
    val showInStack: (WidgetKey, Int) -> Unit = { _, _ -> },
    /** The menu's "Remove from Stack" and Edit Stack sheet. */
    val unstack: (WidgetKey) -> Unit = {},
    val reorderStack: (WidgetKey, Int, Int) -> Unit = { _, _, _ -> },
    val removeFromStack: (WidgetKey, Int) -> Unit = { _, _ -> },
    /** Customize (M4). */
    val openCustomize: () -> Unit = {},
    val closeCustomize: () -> Unit = {},
    val setIconStyle: (IconStyle) -> Unit = {},
    /** The installed icon packs (S-030); reads the package manager, so off the main thread. */
    val iconPacks: () -> List<IconPack> = { emptyList() },
    /** Edit Icon (S-031): a pack's icons for an app, one icon small, the app's choice, and choosing. Off the main thread but the last. */
    val iconsIn: (pack: String, app: AppEntry) -> List<String> = { _, _ -> emptyList() },
    val iconPreview: (pack: String, name: String, px: Int) -> ImageBitmap? = { _, _, _ -> null },
    val iconChoiceOf: (AppEntry) -> IconChoice? = { null },
    val ownIcon: (AppEntry) -> ImageBitmap? = { null },
    val setAppIcon: (AppEntry, IconChoice?) -> Unit = { _, _ -> },
    /** Tinted's wallpaper color (S-033), off the main thread. */
    val wallpaperTint: () -> Int? = { null },
    /** The user's chosen photo for the built-in Photos widget. */
    val widgetPhoto: StateFlow<ImageBitmap?> = MutableStateFlow(null),
    /** Wallpaper selector in Customize: preview of a picked photo, pickers, and applying. */
    val pickedWallpaper: StateFlow<ImageBitmap?> = MutableStateFlow(null),
    val pickWallpaper: () -> Unit = {},
    val applyWallpaper: (WallpaperSource.WallpaperTarget) -> Unit = {},
    val clearPickedWallpaper: () -> Unit = {},
    val openSystemWallpaper: () -> Unit = {},
)
