package io.github.matguitarist.orchard.ui

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/** What opens over the Home Screen: an icon's menu, the remove alert, the edit menu. */
@Composable
fun BoxScope.HomeOverlays(c: HomeController, look: GlassLook, metrics: HomeMetrics, safeTop: Dp) {
    val density = LocalDensity.current
    val geometry = c.geometry
    c.iconMenu?.let { hit ->
        Scrim { c.iconMenu = null }
        val rect = geometry.iconRect(hit.topLeft)
        val menuHeight = with(density) { (maxOf(metrics.menuRow, 48.dp) + 8.dp).toPx() }
        val below = rect.bottom + with(density) { 12.dp.toPx() }
        val y = if (below + menuHeight < geometry.dockTop) below else rect.top - menuHeight - with(density) { 12.dp.toPx() }
        val menuWidth = with(density) { metrics.menuWidth.toPx() }
        val margin = with(density) { 16.dp.toPx() }
        val x = rect.left.coerceIn(margin, geometry.width - menuWidth - margin)
        GlassMenu(
            listOf(MenuRow(stringResource(R.string.edit_home_screen)) { c.iconMenu = null; c.actions.startEditing() }),
            look, metrics,
            Modifier.offset { IntOffset(x.toInt(), y.toInt()) },
        )
    }
    c.removing?.let { app ->
        // An alert waits for an answer: tapping outside it does nothing, as on iOS.
        Scrim { }
        RemoveAlert(
            app, look, metrics,
            onRemoveFromHome = { c.removing = null; c.actions.removeFromHome(app.key) },
            onUninstall = { c.removing = null; c.actions.uninstall(app) },
            onCancel = { c.removing = null },
            modifier = Modifier.align(Alignment.Center),
        )
    }
    c.categoryMenu?.let { menu -> CategoryMenuOverlay(c, menu, look, metrics, safeTop) }
    if (c.editMenu) {
        Scrim { c.editMenu = false }
        GlassMenu(
            listOf(
                MenuRow(stringResource(R.string.add_widget), onClick = null),
                MenuRow(stringResource(R.string.customize), onClick = null),
                MenuRow(stringResource(R.string.edit_pages), onClick = null),
                MenuRow(stringResource(R.string.settings), onClick = c.actions.openSettings?.let { open -> { c.editMenu = false; open() } }),
            ),
            look, metrics,
            Modifier.align(Alignment.TopStart).padding(start = metrics.topButtonLeft, top = safeTop + 4.dp + metrics.topButtonHeight + 8.dp),
        )
    }
}
