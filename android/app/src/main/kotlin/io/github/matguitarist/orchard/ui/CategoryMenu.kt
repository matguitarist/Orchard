package io.github.matguitarist.orchard.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.Category
import io.github.matguitarist.orchard.data.Profile
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/**
 * The menu a long press on an app opens in the App Library (S-017): every category, the app's own checked.
 * Picking one files the app there at once. It opens under the icon, or above it when there's no room.
 */
@Composable
fun CategoryMenuOverlay(c: HomeController, menu: CategoryMenu, look: GlassLook, metrics: HomeMetrics, safeTop: Dp) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val close = { c.categoryMenu = null }
    BackHandler(onBack = close)
    Scrim(close)
    val current = c.apps[menu.app.key]?.category ?: menu.app.category
    val hidden = menu.app.key in c.layout.hidden
    val locked = menu.app.key in c.layout.locked
    // As on iOS, an app that isn't on the Home Screen offers to go there (S-058).
    val addRow = if (menu.app.key in c.layout.homeApps) emptyList() else listOf(
        MenuRow(stringResource(R.string.library_add_to_home), glyph = MenuGlyph.AddToHome) {
            close()
            c.libraryGroup = null
            c.librarySearch = false
            c.actions.addToHome(menu.app.key)
        },
    )
    // Private space has its own system lock and its apps aren't stored in layout.db.
    val lockRow = if (menu.app.profile == Profile.Private) emptyList() else listOf(
        MenuRow(
            stringResource(if (locked) R.string.app_lock_disable else R.string.app_lock_enable),
            glyph = if (locked) MenuGlyph.BiometricsOff else MenuGlyph.Biometrics,
        ) {
            close()
            c.actions.setAppLocked(menu.app, !locked)
        },
    )
    val rows = addRow + Category.entries.map { category ->
        MenuRow(categoryName(category, context), checked = category == current) {
            close()
            if (category != current) c.actions.chooseCategory(menu.app, category)
        }
    } + MenuRow(stringResource(R.string.app_info), glyph = MenuGlyph.AppInfo) {
        close()
        c.actions.appInfo(menu.app)
    } + lockRow + MenuRow(
        stringResource(if (hidden) R.string.library_show_app else R.string.library_hide_app),
        glyph = if (hidden) MenuGlyph.Show else MenuGlyph.Hide,
    ) {
        close()
        c.actions.setHidden(menu.app.key, !hidden)
    }
    val margin = with(density) { 16.dp.toPx() }
    AnchoredMenu(menu.anchor, top = with(density) { safeTop.toPx() } + margin, bottom = c.geometry.height - margin) {
        GlassMenu(rows, look, metrics, title = stringResource(R.string.category_menu_title, menu.app.label))
    }
}
