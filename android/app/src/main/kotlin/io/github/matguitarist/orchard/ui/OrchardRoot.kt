package io.github.matguitarist.orchard.ui

import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import io.github.matguitarist.androidlib.glass.LocalGlassStrength
import io.github.matguitarist.androidlib.glass.LocalTiltLight
import io.github.matguitarist.androidlib.glass.LocalWallpaperZoom
import io.github.matguitarist.androidlib.glass.WallpaperZoom
import io.github.matguitarist.androidlib.glass.rememberTiltLight

import io.github.matguitarist.orchard.ui.theme.LocalTintPreview
import io.github.matguitarist.orchard.ui.theme.TintPreview
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import io.github.matguitarist.orchard.ui.theme.LocalIconShape
import io.github.matguitarist.orchard.ui.theme.LocalIconClip
import androidx.compose.ui.graphics.RectangleShape
import io.github.matguitarist.orchard.ui.theme.composeShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.matguitarist.orchard.HomeViewModel
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.WelcomeStep
import io.github.matguitarist.orchard.data.WidgetSize
import io.github.matguitarist.orchard.data.BuiltInWidget
import io.github.matguitarist.orchard.system.WidgetChoice

@Composable
fun OrchardRoot(
    model: HomeViewModel,
    onSetHome: () -> Unit,
    onAllowWallpaper: () -> Unit,
    onAllowBadges: () -> Unit,
    onDoubleTapLock: () -> Unit = {},
    onExportLayout: () -> Unit,
    onImportLayout: () -> Unit,
    onChooseBackupFolder: () -> Unit = {},
    onHomeSettings: () -> Unit,
    onAddWidget: (WidgetChoice, WidgetSize, Int) -> Unit,
    onOpenBuiltIn: (BuiltInWidget) -> Unit,
    onAskContacts: () -> Unit = {},
    onPickWallpaper: () -> Unit = {},
    onSystemWallpaper: () -> Unit = {},
    onAuthenticate: (String, String?, () -> Unit) -> Unit = { _, _, run -> run() },
) {
    val context = LocalContext.current
    val state by model.state.collectAsStateWithLifecycle()
    // Everything shaped like an icon takes the shape Customize chose (S-028).
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    LaunchedEffect(systemDark) { model.setSystemDark(systemDark) }
    val tintPreview = remember { TintPreview() }
    tintPreview.rendered = state.renderedTint
    tintPreview.tinted = state.iconStyle.look == io.github.matguitarist.orchard.data.IconLook.Tinted && state.iconStyle.pack == null
    // The style's own squircle stands in for iOS's when Customize keeps the default shape (S-061).
    val theme = io.github.matguitarist.orchard.ui.theme.OrchardTheme.of(state.layout.style)
    val iconShape = if (state.iconStyle.shape == io.github.matguitarist.orchard.data.IconShape.Squircle) theme.shapes.icon else state.iconStyle.shape.composeShape()
    val badges = io.github.matguitarist.orchard.system.BadgeListener.badges.collectAsStateWithLifecycle()
    // Material You's colors from the wallpaper, for the Pixel style's panels (S-065).
    val tonal = remember(context, systemDark) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            io.github.matguitarist.orchard.ui.theme.TonalColors(
                androidx.compose.material3.dynamicLightColorScheme(context).surfaceContainerHigh,
                androidx.compose.material3.dynamicDarkColorScheme(context).surfaceContainerHigh,
            )
        } else io.github.matguitarist.orchard.ui.theme.TonalColors.Neutral
    }
    CompositionLocalProvider(
        io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme provides theme,
        LocalBadges provides badges,
        LocalLockedApps provides state.layout.locked,
        LocalIconShape provides iconShape,
        LocalIconClip provides if (state.iconStyle.pack != null) RectangleShape else iconShape,
        io.github.matguitarist.orchard.ui.theme.LocalIconFilter provides theme.iconFilter,
        io.github.matguitarist.orchard.ui.theme.LocalTonalColors provides tonal,
        LocalTintPreview provides tintPreview,
        LocalTiltLight provides rememberTiltLight(),
        LocalGlassStrength provides state.glassStrength,
        LocalWallpaperZoom provides remember { WallpaperZoom() },
    ) {
    Box(Modifier.fillMaxSize()) {
        HomeScreen(
            layout = state.layout,
            apps = state.apps,
            editing = state.editing,
            homePresses = state.homePresses,
            wallpaper = state.wallpaper,
            frostedGlass = !state.powerSave,
            actions = remember(model, context, onAuthenticate) {
                HomeActions(
                    open = model::open,
                    move = model::move,
                    merge = model::merge,
                    moveGroup = model::moveGroup,
                    mergeGroup = model::mergeGroup,
                    reorderInFolder = model::reorderInFolder,
                    renameFolder = model::renameFolder,
                    recolorFolder = model::recolorFolder,
                    startEditing = model::startEditing,
                    finishEditing = model::finishEditing,
                    removeFromHome = model::removeFromHome,
                    uninstall = { app ->
                        if (app.key in model.state.value.layout.locked) {
                            onAuthenticate(context.getString(R.string.app_lock_unlock_title, app.label), null) {
                                model.uninstall(app)
                            }
                        } else {
                            model.uninstall(app)
                        }
                    },
                    appInfo = model::openAppInfo,
                    openSettings = model::openSettings,
                    lockScreen = io.github.matguitarist.orchard.system.LockService::lock,
                    setProfileLocked = model::setProfileLocked,
                    setHidden = model::setHidden,
                    setAppLocked = { app, locked ->
                        if (locked) {
                            onAuthenticate(
                                context.getString(R.string.app_lock_enable_title, app.label),
                                context.getString(R.string.app_lock_enable_subtitle),
                            ) { model.setAppLocked(app.key, true) }
                        } else {
                            onAuthenticate(
                                context.getString(R.string.app_lock_disable_title),
                                context.getString(R.string.app_lock_disable_subtitle, app.label),
                            ) { model.setAppLocked(app.key, false) }
                        }
                    },
                    unlockApp = { app, onSuccess ->
                        onAuthenticate(context.getString(R.string.app_lock_unlock_title, app.label), null, onSuccess)
                    },
                    addToHome = model::addToHome,
                    chooseCategory = model::chooseCategory,
                    shortcutsOf = model::shortcutsOf,
                    allShortcuts = model::allShortcuts,
                    shortcutEntry = model::shortcutEntry,
                    openShortcut = { shortcut, bounds, options ->
                        val s = model.state.value
                        val lockedKey = s.layout.locked.firstOrNull {
                            it.packageName == shortcut.key.packageName && it.userSerial == shortcut.key.userSerial
                        }
                        if (lockedKey != null) {
                            val label = s.apps[lockedKey]?.label ?: shortcut.label
                            onAuthenticate(context.getString(R.string.app_lock_unlock_title, label), null) {
                                model.openShortcut(shortcut, bounds, options)
                            }
                        } else {
                            model.openShortcut(shortcut, bounds, options)
                        }
                    },
                    removeShortcut = model::removeShortcut,
                    arrangePages = model::arrangePages,
                    widgetGallery = model::widgetGallery,
                    widgetPreview = model.widgets::preview,
                    addWidget = onAddWidget,
                    widgetView = model.widgets::view,
                    resizeWidget = model.widgets::resize,
                    widgetSizes = model.widgets::sizesOf,
                    setWidgetSize = model::resizeWidget,
                    removeWidget = model::removeWidget,
                    calendar = model.calendar.today,
                    openBuiltIn = onOpenBuiltIn,
                    stackWidget = model::stackWidget,
                    showInStack = model::showInStack,
                    unstack = model::unstack,
                    reorderStack = model::reorderStack,
                    removeFromStack = model::removeFromStack,
                    setSmartRotate = model::setSmartRotate,
                    askContacts = onAskContacts,
                    removeFromToday = model::removeFromToday,
                    moveInToday = model::moveInToday,
                    openCustomize = model::openCustomize,
                    closeCustomize = model::closeCustomize,
                    setIconStyle = model::setIconStyle,
                    iconPacks = model::iconPacks,
                    iconsIn = model::iconsIn,
                    iconPreview = model::iconPreview,
                    iconChoiceOf = model::iconChoiceOf,
                    ownIcon = model::ownIcon,
                    setAppIcon = model::setAppIcon,
                    wallpaperTint = model::wallpaperTint,
                    widgetPhoto = model.widgetPhoto,
                    pickedWallpaper = model.pickedWallpaper,
                    pickWallpaper = onPickWallpaper,
                    applyWallpaper = model::applyWallpaper,
                    clearPickedWallpaper = model::clearPickedWallpaper,
                    openSystemWallpaper = onSystemWallpaper,
                )
            },
            modifier = Modifier.fillMaxSize(),
            launches = state.launches,
            shortcuts = state.shortcuts,
            icons = model.icons,
            iconStyle = state.iconStyle,
            customizing = state.customizing,
            profiles = state.profiles.others,
            panWallpaper = state.panWallpaper,
            showLabels = state.showLabels,
        )
        AnimatedVisibility(
            state.settings,
            enter = fadeIn(LocalOrchardTheme.current.motion.fadeIn.spec()) + scaleIn(LocalOrchardTheme.current.motion.scaleIn.spec(), initialScale = 0.94f),
            exit = fadeOut(LocalOrchardTheme.current.motion.fadeOut.spec()) + scaleOut(LocalOrchardTheme.current.motion.scaleOut.spec(), targetScale = 0.94f),
        ) {
            SettingsScreen(
                SettingsModel(
                    isHome = state.isHome,
                    wallpaperAccess = state.wallpaperAccess,
                    badgeAccess = state.badgeAccess,
                    onBadgeAccess = onAllowBadges,
                    doubleTapLock = state.lockAccess,
                    onDoubleTapLock = onDoubleTapLock,
                    onExportLayout = { model.clearBackupResult(); onExportLayout() },
                    onImportLayout = { model.clearBackupResult(); onImportLayout() },
                    backup = state.backup,
                    backupFolder = state.backupFolder,
                    lastBackup = state.lastBackup,
                    backupFailed = state.backupFailed,
                    onWeeklyBackup = { on -> if (on) onChooseBackupFolder() else model.stopWeeklyBackup() },
                    language = state.language,
                    onSetHome = onSetHome,
                    onHomeSettings = onHomeSettings,
                    onWallpaperAccess = onAllowWallpaper,
                    onLanguage = model::setLanguage,
                    newApps = state.newApps,
                    onNewApps = model::setNewApps,
                    glassStrength = state.glassStrength,
                    onGlassStrength = model::setGlassStrength,
                    panWallpaper = state.panWallpaper,
                    onPanWallpaper = model::setPanWallpaper,
                    onChangeWallpaper = onSystemWallpaper,
                    style = state.layout.style,
                    onStyle = model::setStyle,
                    glassShown = theme.usesGlass,
                    grid = state.layout.grid,
                    onGrid = model::setGrid,
                    showLabels = state.showLabels,
                    onShowLabels = model::setShowLabels,
                    onClose = model::closeSettings,
                ),
            )
        }
        when (state.step) {
            WelcomeStep.Home -> Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))) {
                WelcomeCard.Home(refused = state.homeRefused, onSetHome = onSetHome)
            }
            WelcomeStep.Glass -> Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))) {
                WelcomeCard.Glass(onAllow = onAllowWallpaper, onNotNow = model::skipGlass)
            }
            WelcomeStep.Done -> Unit
        }
    }
    }
}
