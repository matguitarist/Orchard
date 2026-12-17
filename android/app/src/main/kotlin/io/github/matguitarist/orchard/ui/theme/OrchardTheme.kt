package io.github.matguitarist.orchard.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontFamily
import io.github.matguitarist.orchard.data.Grid
import io.github.matguitarist.orchard.data.HomeStyle

/**
 * What a surface is made of: iOS's Liquid Glass, One UI's frosted panel (blurred wallpaper, no rim or lensing),
 * Material You's tonal color from the wallpaper (Pixel), a plain solid panel (Nothing), or nothing at all
 * (a bare dock and page dots).
 */
enum class Material { LiquidGlass, Frosted, Tonal, Solid, None }

/**
 * A long-press menu: iOS's list with icons at the end, One UI's shortcuts list with the app's own actions as a row of
 * icons under it, or Material's list with icons first and no lines between rows (Pixel).
 */
enum class MenuLayout { List, ShortcutsThenIcons, IconsFirst }

/**
 * An alert: iOS's centered card with stacked capsules, One UI's card at the bottom with its buttons side by side, or
 * a Material dialog, centered with its buttons side by side.
 */
enum class AlertLayout { Centered, Bottom, Dialog }

/** The Apps screen: One UI's pages that turn sideways, or a list that scrolls up and down (Pixel, Nothing). */
enum class AppsLayout { Pages, Scroll }

/** Under the pages: iOS's Search pill that turns into dots while the pages move, One UI's dots, or Pixel's dots that show only while the pages move. */
enum class PageIndicator { SearchPill, Dots, DotsWhileMoving }

/** The surfaces a theme dresses; each can be made of its own [Material]. */
enum class Surface { Dock, Pill, Folder, FolderPanel, FolderTitle, Menu, MenuButton, Sheet, Alert, Widget, LibraryTile, LibraryPanel, SearchField, ClearIcon, EditPages, Today }

/** Where a swipe left past the last page, or a swipe up, leads: iOS's App Library page, or One UI's Apps screen (S-063). */
enum class AppsScreen { Library, Apps }

/** The shapes everything takes; the icon shape itself is Customize's choice (S-028), [icon] is its default. */
class ThemeShapes(val icon: Shape, val dock: Shape, val folderPanel: Shape, val libraryPanel: Shape)

/** The type of app names under icons; null keeps the app's own font (the system font). */
class ThemeType(val label: FontFamily?)

/**
 * The whole look of a Home Screen style (S-059): sizes, shapes, materials, type, motion, and which apps screen it uses.
 * Screens read it from [LocalOrchardTheme] and never the iOS numbers directly, so a second style is a new theme.
 */
class OrchardTheme(
    val style: HomeStyle,
    val spec: MetricSpec,
    val shapes: ThemeShapes,
    val motion: ThemeMotion,
    val type: ThemeType,
    val appsScreen: AppsScreen,
    val pageIndicator: PageIndicator,
    val menuLayout: MenuLayout,
    val alertLayout: AlertLayout,
    /** Whether folders can take a color (S-062). */
    val folderColors: Boolean,
    private val materials: (Surface) -> Material,
    val appsLayout: AppsLayout = AppsLayout.Pages,
    /** Pixel's date over the first page (S-065). */
    val glance: Boolean = false,
    /** Drawn over every app icon: Nothing's black and white (S-066). */
    val iconFilter: androidx.compose.ui.graphics.ColorFilter? = null,
    /** The current page's dot: Nothing's red; white otherwise. */
    val dotAccent: androidx.compose.ui.graphics.Color? = null,
) {
    fun material(surface: Surface): Material = materials(surface)

    /** Whether anything is Liquid Glass, so Settings › Glass Strength has something to change. */
    val usesGlass: Boolean get() = Surface.entries.any { material(it) == Material.LiquidGlass }

    /** The style's measurements on this screen. */
    fun metrics(screenWidthDp: Float, navBarDp: Float, grid: Grid, screenHeightDp: Float, safeTopDp: Float): HomeMetrics =
        HomeMetrics(screenWidthDp, HomeMetrics.liftFor(screenWidthDp, navBarDp, spec), grid, screenHeightDp, safeTopDp, spec)

    companion object {
        val Ios = OrchardTheme(
            style = HomeStyle.Ios,
            spec = MetricSpec.Ios,
            shapes = ThemeShapes(OrchardShapes.Icon, OrchardShapes.Dock, OrchardShapes.FolderPanel, OrchardShapes.LibraryPanel),
            motion = ThemeMotion.Ios,
            type = ThemeType(label = null),
            appsScreen = AppsScreen.Library,
            pageIndicator = PageIndicator.SearchPill,
            menuLayout = MenuLayout.List,
            alertLayout = AlertLayout.Centered,
            folderColors = false,
            materials = { Material.LiquidGlass },
        )

        /**
         * One UI 7 and 8, by eye from Samsung's published screens (S-061): a 4 × 6 grid of rounder squircles, a dock with
         * no platter whose apps line up with the grid's columns, and page dots just above it. Frosted panels, menus with
         * an icon row, bottom alerts and colored folders (S-062). A swipe up opens the Apps screen (S-063). Quicker motion with little bounce (S-064).
         */
        val OneUi = OrchardTheme(
            style = HomeStyle.OneUi,
            spec = MetricSpec.OneUi,
            shapes = ThemeShapes(OrchardShapes.OneUiIcon, OrchardShapes.Dock, OrchardShapes.FolderPanel, OrchardShapes.LibraryPanel),
            motion = ThemeMotion.OneUi,
            type = ThemeType(label = null),
            appsScreen = AppsScreen.Apps,
            pageIndicator = PageIndicator.Dots,
            menuLayout = MenuLayout.ShortcutsThenIcons,
            alertLayout = AlertLayout.Bottom,
            folderColors = true,
            materials = { if (it == Surface.Dock || it == Surface.Pill) Material.None else Material.Frosted },
        )

        /**
         * Android 16 on a Pixel, by eye from Google's published screens (S-065): round icons, the date over the first
         * page, a search bar under a dock with no platter, page dots only while the pages move, Material You panels in
         * the wallpaper's colors, a plain list for menus, an app drawer that scrolls, Material dialogs. Measured against
         * the Pixel Launcher on the owner's Pixel 7 Pro.
         */
        val Pixel = OrchardTheme(
            style = HomeStyle.Pixel,
            spec = MetricSpec.Pixel,
            shapes = ThemeShapes(OrchardShapes.Circle, OrchardShapes.Dock, OrchardShapes.MaterialPanel, OrchardShapes.MaterialPanel),
            motion = ThemeMotion.Material,
            type = ThemeType(label = null),
            appsScreen = AppsScreen.Apps,
            pageIndicator = PageIndicator.DotsWhileMoving,
            menuLayout = MenuLayout.IconsFirst,
            alertLayout = AlertLayout.Dialog,
            folderColors = false,
            materials = { if (it == Surface.Dock || it == Surface.Pill) Material.None else Material.Tonal },
            appsLayout = AppsLayout.Scroll,
            glance = true,
        )

        /**
         * Nothing OS 3, by eye from Nothing's published screens (S-066): round icons in black and white, plain solid
         * panels, a red dot for the current page, an app drawer that scrolls. None of Nothing's fonts or icons.
         */
        val Nothing = OrchardTheme(
            style = HomeStyle.Nothing,
            spec = MetricSpec.Nothing,
            shapes = ThemeShapes(OrchardShapes.Circle, OrchardShapes.Dock, OrchardShapes.MaterialPanel, OrchardShapes.MaterialPanel),
            motion = ThemeMotion.Material,
            type = ThemeType(label = null),
            appsScreen = AppsScreen.Apps,
            pageIndicator = PageIndicator.Dots,
            menuLayout = MenuLayout.List,
            alertLayout = AlertLayout.Dialog,
            folderColors = false,
            materials = { if (it == Surface.Dock || it == Surface.Pill) Material.None else Material.Solid },
            appsLayout = AppsLayout.Scroll,
            iconFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0f) }),
            dotAccent = androidx.compose.ui.graphics.Color(0xFFD71921),
        )

        fun of(style: HomeStyle): OrchardTheme = when (style) {
            HomeStyle.Ios -> Ios
            HomeStyle.OneUi -> OneUi
            HomeStyle.Pixel -> Pixel
            HomeStyle.Nothing -> Nothing
        }
    }
}

val LocalOrchardTheme = staticCompositionLocalOf { OrchardTheme.Ios }
