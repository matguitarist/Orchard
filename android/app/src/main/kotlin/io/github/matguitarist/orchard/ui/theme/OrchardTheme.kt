package io.github.matguitarist.orchard.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontFamily
import io.github.matguitarist.orchard.data.Grid

/** The Home Screen a style copies (S-059). iOS is the only one until One UI (S-060). */
enum class HomeStyle { Ios }

/** What a surface is made of. One UI's frosted panels come with S-061. */
enum class Material { LiquidGlass }

/** The surfaces a theme dresses; each can be made of its own [Material]. */
enum class Surface { Dock, Pill, Folder, FolderPanel, FolderTitle, Menu, MenuButton, Sheet, Alert, Widget, LibraryTile, LibraryPanel, SearchField, ClearIcon, EditPages, Today }

/** Which screen lists every app: iOS's App Library page; One UI's Apps screen comes with S-063. */
enum class AppsScreen { Library }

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
    private val materials: (Surface) -> Material,
) {
    fun material(surface: Surface): Material = materials(surface)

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
            materials = { Material.LiquidGlass },
        )
    }
}

val LocalOrchardTheme = staticCompositionLocalOf { OrchardTheme.Ios }
