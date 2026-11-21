package io.github.matguitarist.orchard.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.Category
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
    val rows = Category.entries.map { category ->
        MenuRow(categoryName(category, context), checked = category == current) {
            close()
            if (category != current) c.actions.chooseCategory(menu.app, category)
        }
    }
    val gap = with(density) { 12.dp.toPx() }
    val margin = with(density) { 16.dp.toPx() }
    val top = with(density) { safeTop.toPx() } + margin
    Layout(
        content = { GlassMenu(rows, look, metrics, title = stringResource(R.string.category_menu_title, menu.app.label)) },
        modifier = Modifier.fillMaxSize(),
    ) { measurables, constraints ->
        val placeable = measurables.first().measure(Constraints())
        layout(constraints.maxWidth, constraints.maxHeight) {
            val a = menu.anchor
            val x = a.left.coerceIn(margin, constraints.maxWidth - placeable.width - margin)
            val below = a.bottom + gap
            val above = a.top - gap - placeable.height
            val y = when {
                below + placeable.height <= constraints.maxHeight - margin -> below
                above >= top -> above
                else -> (constraints.maxHeight - margin - placeable.height).coerceAtLeast(top)
            }
            placeable.place(x.toInt(), y.toInt())
        }
    }
}
