package io.github.matguitarist.orchard.ui

import io.github.matguitarist.androidlib.shell.AppLanguage
import io.github.matguitarist.androidlib.shell.label
import io.github.matguitarist.androidlib.glass.GlassStrength

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import io.github.matguitarist.orchard.BuildConfig
import io.github.matguitarist.orchard.R
import io.github.matguitarist.androidlib.shell.AutoBackup
import io.github.matguitarist.orchard.data.Grid
import io.github.matguitarist.orchard.data.HomeStyle
import io.github.matguitarist.orchard.ui.theme.OrchardTheme
import io.github.matguitarist.orchard.data.NewApps

/** What the Settings page shows and can do (S-011). */
class SettingsModel(
    val isHome: Boolean,
    val wallpaperAccess: Boolean,
    val language: AppLanguage,
    val onSetHome: () -> Unit,
    val onHomeSettings: () -> Unit,
    val onWallpaperAccess: () -> Unit,
    val onLanguage: (AppLanguage) -> Unit,
    val newApps: NewApps = NewApps.HomeScreen,
    val onNewApps: (NewApps) -> Unit = {},
    val badgeAccess: Boolean = false,
    val onExportLayout: () -> Unit = {},
    val onImportLayout: () -> Unit = {},
    val backup: io.github.matguitarist.orchard.BackupResult? = null,
    val onBadgeAccess: () -> Unit = {},
    /** Double-tap to lock: whether Orchard's accessibility switch is on, and the way to it. */
    val doubleTapLock: Boolean = false,
    val onDoubleTapLock: () -> Unit = {},
    val glassStrength: Float = io.github.matguitarist.androidlib.glass.GlassStrength.DEFAULT,
    val onGlassStrength: (Float) -> Unit = {},
    val panWallpaper: Boolean = false,
    val onPanWallpaper: (Boolean) -> Unit = {},
    val onChangeWallpaper: () -> Unit = {},
    /** Settings › Home Screen Style (S-060), and whether Glass Strength has anything to change in it. */
    val style: HomeStyle = HomeStyle.Ios,
    val onStyle: (HomeStyle) -> Unit = {},
    val glassShown: Boolean = true,
    /** Settings › Home Screen Grid and Show App Names. */
    val grid: Grid = Grid.Default,
    val onGrid: (Grid) -> Unit = {},
    val showLabels: Boolean = true,
    val onShowLabels: (Boolean) -> Unit = {},
    /** Weekly Back Up (S-051): the folder's name when on. */
    val backupFolder: String? = null,
    val lastBackup: java.time.LocalDate? = null,
    val backupFailed: Boolean = false,
    val onWeeklyBackup: (Boolean) -> Unit = {},
    val onClose: () -> Unit,
)

/**
 * Orchard's Settings, laid out like iOS Settings: a large title and grouped inset lists. The back gesture,
 * Done, and the Home button return to the Home Screen.
 */
@Composable
fun SettingsScreen(model: SettingsModel, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val colors = if (dark) SettingsColors.Dark else SettingsColors.Light
    BackHandler(onBack = model.onClose)
    // Dark status bar icons on the light page; the Home Screen puts them back to light.
    val view = LocalView.current
    DisposableEffect(dark) {
        val window = (view.context as? Activity)?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        bars?.isAppearanceLightStatusBars = !dark
        bars?.isAppearanceLightNavigationBars = !dark
        onDispose {
            bars?.isAppearanceLightStatusBars = false
            bars?.isAppearanceLightNavigationBars = false
        }
    }
    Column(
        modifier
            .fillMaxSize()
            .background(colors.page)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClick = model.onClose).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.done), style = TextStyle(color = colors.accent, fontSize = 17.sp, fontWeight = FontWeight.SemiBold))
            }
        }
        Text(
            stringResource(R.string.settings),
            modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 20.dp).semantics { heading() },
            style = TextStyle(color = colors.ink, fontSize = 34.sp, fontWeight = FontWeight.Bold),
        )

        if (!model.isHome) {
            Group(colors) {
                Row(colors, stringResource(R.string.settings_set_home), labelColor = colors.accent, onClick = model.onSetHome)
            }
        }
        Group(colors, footer = stringResource(R.string.settings_wallpaper_footer)) {
            Row(
                colors, stringResource(R.string.settings_home_app),
                value = stringResource(if (model.isHome) R.string.app_name else R.string.settings_home_other),
                onClick = model.onHomeSettings,
            )
            Divider(colors)
            Row(
                colors, stringResource(R.string.settings_wallpaper_access),
                value = stringResource(if (model.wallpaperAccess) R.string.settings_on else R.string.settings_off),
                onClick = model.onWallpaperAccess,
            )
        }
        Group(colors, footer = stringResource(R.string.settings_badges_footer)) {
            Row(
                colors, stringResource(R.string.settings_badges),
                value = stringResource(if (model.badgeAccess) R.string.settings_on else R.string.settings_off),
                onClick = model.onBadgeAccess,
            )
        }
        Group(colors, footer = stringResource(R.string.settings_double_tap_lock_footer)) {
            Row(
                colors, stringResource(R.string.settings_double_tap_lock),
                value = stringResource(if (model.doubleTapLock) R.string.settings_on else R.string.settings_off),
                onClick = model.onDoubleTapLock,
            )
        }
        Group(colors, header = stringResource(R.string.settings_style), footer = stringResource(if (model.glassShown) R.string.settings_style_footer else R.string.settings_style_footer_no_glass)) {
            HomeStyle.entries.forEachIndexed { i, style ->
                if (i > 0) Divider(colors)
                StyleRow(colors, stringResource(style.label), style, selected = style == model.style) { model.onStyle(style) }
            }
        }
        if (model.glassShown) {
            Group(colors, header = stringResource(R.string.settings_glass), footer = stringResource(R.string.settings_glass_footer)) {
                GlassSlider(colors, model.glassStrength, model.onGlassStrength)
            }
        }
        Group(colors, footer = stringResource(R.string.settings_pan_wallpaper_footer)) {
            Row(colors, stringResource(R.string.settings_change_wallpaper), onClick = model.onChangeWallpaper)
            Divider(colors)
            ToggleRow(colors, stringResource(R.string.settings_pan_wallpaper), model.panWallpaper, model.onPanWallpaper)
        }
        Group(colors, header = stringResource(R.string.settings_grid), footer = stringResource(R.string.settings_grid_footer)) {
            Grid.entries.forEachIndexed { i, grid ->
                if (i > 0) Divider(colors)
                CheckRow(colors, stringResource(R.string.settings_grid_size, grid.columns, grid.rows), selected = grid == model.grid) { model.onGrid(grid) }
            }
        }
        Group(colors, footer = stringResource(R.string.settings_app_names_footer)) {
            ToggleRow(colors, stringResource(R.string.settings_app_names), model.showLabels, model.onShowLabels)
        }
        Group(colors, header = stringResource(R.string.settings_layout), footer = backupFooter(model.backup)) {
            Row(colors, stringResource(R.string.settings_export_layout), labelColor = colors.accent, onClick = model.onExportLayout)
            Divider(colors)
            Row(colors, stringResource(R.string.settings_import_layout), labelColor = colors.accent, onClick = model.onImportLayout)
        }
        Group(colors, footer = weeklyBackupFooter(model)) {
            ToggleRow(colors, stringResource(R.string.settings_weekly_backup), model.backupFolder != null, model.onWeeklyBackup)
        }
        Group(colors, header = stringResource(R.string.settings_new_apps), footer = stringResource(R.string.settings_new_apps_footer)) {
            NewApps.entries.forEachIndexed { i, choice ->
                if (i > 0) Divider(colors)
                val label = stringResource(if (choice == NewApps.HomeScreen) R.string.settings_new_apps_home else R.string.settings_new_apps_library)
                CheckRow(colors, label, selected = choice == model.newApps) { model.onNewApps(choice) }
            }
        }
        Group(colors, header = stringResource(R.string.settings_language)) {
            AppLanguage.entries.forEachIndexed { i, language ->
                if (i > 0) Divider(colors)
                LanguageRow(colors, language, selected = language == model.language) { model.onLanguage(language) }
            }
        }
        Group(colors, header = stringResource(R.string.settings_about), footer = stringResource(R.string.settings_privacy)) {
            Row(colors, stringResource(R.string.settings_version), value = BuildConfig.VERSION_NAME)
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** Under Weekly Back Up (S-051): where the copies go and the last one's day, or what it would do. */
@Composable
private fun weeklyBackupFooter(model: SettingsModel): String {
    val folder = model.backupFolder ?: return stringResource(R.string.settings_weekly_backup_off)
    if (model.backupFailed) return stringResource(R.string.settings_weekly_backup_failed, folder)
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val last = model.lastBackup?.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(locale))
        ?: stringResource(R.string.settings_weekly_backup_none)
    return stringResource(R.string.settings_weekly_backup_on, folder, AutoBackup.KEEP, last)
}

/** Under Export and Import (S-044): what they do, or what the last one did. */
@Composable
private fun backupFooter(result: io.github.matguitarist.orchard.BackupResult?): String = when (result) {
    null -> stringResource(R.string.settings_layout_footer)
    io.github.matguitarist.orchard.BackupResult.Exported -> stringResource(R.string.backup_exported)
    io.github.matguitarist.orchard.BackupResult.Failed -> stringResource(R.string.backup_failed)
    is io.github.matguitarist.orchard.BackupResult.Imported -> buildList {
        add(stringResource(R.string.backup_imported))
        if (result.missing.isNotEmpty()) {
            add(pluralStringResource(R.plurals.backup_missing, result.missing.size, result.missing.size, result.missing.joinToString(", ")))
        }
        if (result.widgetsLost > 0) add(pluralStringResource(R.plurals.backup_widgets_lost, result.widgetsLost, result.widgetsLost))
    }.joinToString(" ")
}

@Composable
private fun Group(colors: SettingsColors, header: String? = null, footer: String? = null, content: @Composable () -> Unit) {
    header?.let {
        Text(
            it,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp).semantics { heading() },
            style = TextStyle(color = colors.secondary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
        )
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(GROUP_CORNER)).background(colors.group)) { content() }
    footer?.let {
        Text(it, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), style = TextStyle(color = colors.secondary, fontSize = 13.sp))
    }
    Spacer(Modifier.height(28.dp))
}

@Composable
private fun Row(colors: SettingsColors, label: String, value: String? = null, labelColor: Color = colors.ink, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f), style = TextStyle(color = labelColor, fontSize = 17.sp))
        value?.let { Text(it, modifier = Modifier.padding(start = 12.dp), style = TextStyle(color = colors.secondary, fontSize = 17.sp)) }
        if (onClick != null && labelColor == colors.ink) {
            Text("›", modifier = Modifier.padding(start = 8.dp), style = TextStyle(color = colors.chevron, fontSize = 22.sp, fontWeight = FontWeight.SemiBold))
        }
    }
}

/** Clear at one end, Tinted at the other (S-037), with the iOS-style track. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun GlassSlider(colors: SettingsColors, value: Float, onChange: (Float) -> Unit) {
    val clear = stringResource(R.string.settings_glass_clear)
    val tinted = stringResource(R.string.settings_glass_tinted)
    val name = stringResource(R.string.settings_glass)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Slider(
            value = value,
            onValueChange = onChange,
            steps = 19,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = name },
            thumb = {
                Box(Modifier.size(28.dp).shadow(4.dp, CircleShape).background(Color.White, CircleShape))
            },
            track = { state ->
                val fraction = (state.value - state.valueRange.start) / (state.valueRange.endInclusive - state.valueRange.start)
                Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                    val r = CornerRadius(size.height / 2)
                    drawRoundRect(colors.track, cornerRadius = r)
                    drawRoundRect(colors.accent, size = Size(size.width * fraction, size.height), cornerRadius = r)
                }
            },
        )
        Row(Modifier.fillMaxWidth()) {
            Text(clear, modifier = Modifier.weight(1f), style = TextStyle(color = colors.secondary, fontSize = 15.sp))
            Text(tinted, style = TextStyle(color = colors.secondary, fontSize = 15.sp))
        }
    }
}

@Composable
private fun LanguageRow(colors: SettingsColors, language: AppLanguage, selected: Boolean, onClick: () -> Unit) {
    CheckRow(colors, language.label(), selected, onClick)
}

/** An on and off setting, with an iOS-style switch. */
@Composable
private fun ToggleRow(colors: SettingsColors, label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f), style = TextStyle(color = colors.ink, fontSize = 17.sp))
        androidx.compose.material3.Switch(
            checked = on,
            onCheckedChange = null,
            colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedTrackColor = SwitchOn, checkedThumbColor = Color.White, checkedBorderColor = SwitchOn,
                uncheckedTrackColor = colors.track, uncheckedThumbColor = Color.White, uncheckedBorderColor = colors.track,
            ),
            thumbContent = null,
        )
    }
}

/** One choice of a list, checked when it's the one in use. */
@Composable
private fun CheckRow(colors: SettingsColors, label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f), style = TextStyle(color = colors.ink, fontSize = 17.sp))
        if (selected) Text("✓", style = TextStyle(color = colors.accent, fontSize = 17.sp, fontWeight = FontWeight.SemiBold))
    }
}

/** A style to choose, with a small picture of its page and dock (S-060). */
@Composable
private fun StyleRow(colors: SettingsColors, label: String, style: HomeStyle, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StylePreview(OrchardTheme.of(style), Modifier.size(40.dp, 72.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, modifier = Modifier.weight(1f), style = TextStyle(color = colors.ink, fontSize = 17.sp))
        if (selected) Text("✓", style = TextStyle(color = colors.accent, fontSize = 17.sp, fontWeight = FontWeight.SemiBold))
    }
}

/** A phone in miniature: four rows of icons in the style's shape, and its dock, with or without a platter. */
@Composable
private fun StylePreview(theme: OrchardTheme, modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier.clearAndSetSemantics {}) {
        val w = size.width
        val h = size.height
        val screen = androidx.compose.ui.geometry.CornerRadius(w * 0.16f)
        drawRoundRect(
            androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF5B6FD8), Color(0xFFB45FA8))),
            cornerRadius = screen,
        )
        val spec = theme.spec
        val scale = w / spec.referenceWidth
        val icon = spec.icon * scale
        val corner = androidx.compose.ui.geometry.CornerRadius(icon * spec.iconCornerRatio)
        val left = (w - 3 * spec.columnPitch * scale - icon) / 2
        val tile = Color.White.copy(alpha = 0.9f)
        // Pixel's search bar under the dock.
        if (spec.searchBar > 0f) {
            drawRoundRect(
                Color.White.copy(alpha = 0.55f),
                topLeft = androidx.compose.ui.geometry.Offset(w * 0.12f, h - (spec.searchBarInset + spec.searchBar) * scale),
                size = androidx.compose.ui.geometry.Size(w * 0.76f, spec.searchBar * scale),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(spec.searchBar * scale / 2),
            )
        }
        for (row in 0 until 4) for (column in 0 until 4) {
            drawRoundRect(
                tile,
                topLeft = androidx.compose.ui.geometry.Offset(left + column * spec.columnPitch * scale, h * 0.1f + row * icon * 1.6f),
                size = androidx.compose.ui.geometry.Size(icon, icon),
                cornerRadius = corner,
            )
        }
        val dockTop = h - (spec.dockInset + spec.dockHeight) * scale
        if (theme.material(io.github.matguitarist.orchard.ui.theme.Surface.Dock) == io.github.matguitarist.orchard.ui.theme.Material.LiquidGlass) {
            drawRoundRect(
                Color.White.copy(alpha = 0.35f),
                topLeft = androidx.compose.ui.geometry.Offset(spec.dockInset * scale, dockTop),
                size = androidx.compose.ui.geometry.Size(w - 2 * spec.dockInset * scale, spec.dockHeight * scale),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(spec.dockCorner * scale),
            )
        }
        val dockIconTop = dockTop + (spec.dockHeight * scale - icon) / 2
        val dockLeft = w / 2 - 1.5f * spec.dockIconPitch * scale - icon / 2
        for (slot in 0 until 4) {
            drawRoundRect(
                tile,
                topLeft = androidx.compose.ui.geometry.Offset(dockLeft + slot * spec.dockIconPitch * scale, dockIconTop),
                size = androidx.compose.ui.geometry.Size(icon, icon),
                cornerRadius = corner,
            )
        }
        val indicatorY = dockTop - h * 0.04f
        if (theme.pageIndicator == io.github.matguitarist.orchard.ui.theme.PageIndicator.SearchPill) {
            drawRoundRect(
                Color.White.copy(alpha = 0.35f),
                topLeft = androidx.compose.ui.geometry.Offset(w * 0.36f, indicatorY - h * 0.02f),
                size = androidx.compose.ui.geometry.Size(w * 0.28f, h * 0.04f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.02f),
            )
        } else {
            for (dot in -1..1) drawCircle(if (dot == -1) theme.dotAccent ?: Color.White else Color.White.copy(alpha = 0.5f), radius = w * 0.025f, center = androidx.compose.ui.geometry.Offset(w / 2 + dot * w * 0.08f, indicatorY))
        }
    }
}

private val HomeStyle.label: Int get() = when (this) {
    HomeStyle.Ios -> R.string.style_ios
    HomeStyle.OneUi -> R.string.style_one_ui
    HomeStyle.Pixel -> R.string.style_pixel
    HomeStyle.Nothing -> R.string.style_nothing
}

@Composable
private fun Divider(colors: SettingsColors) = HorizontalDivider(Modifier.padding(start = 16.dp), thickness = 0.5.dp, color = colors.divider)

private class SettingsColors(
    val page: Color, val group: Color, val ink: Color, val secondary: Color,
    val chevron: Color, val divider: Color, val accent: Color, val track: Color,
) {
    companion object {
        val Light = SettingsColors(
            page = Color(0xFFF2F2F7), group = Color.White, ink = Color.Black, secondary = Color(0x993C3C43),
            chevron = Color(0x4D3C3C43), divider = Color(0x4A3C3C43), accent = Color(0xFF0A7AFF), track = Color(0xFFE3E3E8),
        )
        val Dark = SettingsColors(
            page = Color.Black, group = Color(0xFF1C1C1E), ink = Color.White, secondary = Color(0x99EBEBF5),
            chevron = Color(0x4DEBEBF5), divider = Color(0x5C545458), accent = Color(0xFF3B9BFF), track = Color(0xFF3A3A3C),
        )
    }
}

private val ROW_HEIGHT = 52.dp
private val SwitchOn = Color(0xFF34C759)
private val GROUP_CORNER = 26.dp
