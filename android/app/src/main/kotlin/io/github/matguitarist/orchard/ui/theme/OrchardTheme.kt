package io.github.matguitarist.orchard.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontFamily
import io.github.matguitarist.orchard.data.Grid
import io.github.matguitarist.orchard.data.HomeStyle

/**
 * What a surface is made of: iOS's Liquid Glass, One UI's frosted panel (blurred wallpaper, no rim or lensing),
 * or nothing at all (One UI's bare dock and page dots).
 */
enum class Material { LiquidGlass, Frosted, None }

/** A long-press menu: iOS's list, or One UI's shortcuts list with the app's own actions as a row of icons under it. */
enum class MenuLayout { List, ShortcutsThenIcons }

/** An alert: iOS's centered card with stacked capsules, or One UI's card at the bottom with its buttons side by side. */
enum class AlertLayout { Centered, Bottom }

/** Under the pages: iOS's Search pill that turns into dots while the pages move, or One UI's dots alone. */
enum class PageIndicator { SearchPill, Dots }

/** The surfaces a theme dresses; each can be made of its own [Material]. */
enum class Surface { Dock, Pill, Folder, FolderPanel, FolderTitle, Menu, MenuButton, Sheet, Alert, Widget, LibraryTile, LibraryPanel, SearchField, ClearIcon, EditPages, Today }

/** Which screen lists every app: iOS's App Library page; One UI's Apps screen comes with S-063. */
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

        fun of(style: HomeStyle): OrchardTheme = when (style) {
            HomeStyle.Ios -> Ios
            HomeStyle.OneUi -> OneUi
        }
    }
}

val LocalOrchardTheme = staticCompositionLocalOf { OrchardTheme.Ios }
