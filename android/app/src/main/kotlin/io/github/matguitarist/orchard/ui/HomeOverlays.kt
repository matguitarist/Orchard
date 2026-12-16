package io.github.matguitarist.orchard.ui

import androidx.compose.foundation.layout.navigationBarsPadding
import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import io.github.matguitarist.orchard.ui.theme.AlertLayout
import android.app.ActivityOptions
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalView
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.orchard.data.WidgetKey
import io.github.matguitarist.orchard.data.ShortcutEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/** What opens over the Home Screen: an icon's menu, the remove alert, the edit menu. */
@Composable
fun BoxScope.HomeOverlays(c: HomeController, look: GlassLook, metrics: HomeMetrics, safeTop: Dp) {
    val density = LocalDensity.current
    val geometry = c.geometry
    c.iconMenu?.let { hit ->
        BackHandler { c.iconMenu = null }
        Scrim { c.iconMenu = null }
        val rect = c.layout.spanOf(hit.key).let { (columns, rows) ->
            val r = geometry.itemRect(hit.topLeft, columns, rows)
            // A widget's menu clears its name under it.
            if (hit.key is WidgetKey) r.copy(bottom = r.bottom + with(density) { (metrics.labelGap + metrics.labelHeight).toPx() }) else r
        }
        val margin = with(density) { 16.dp.toPx() }
        // An app's shortcuts come first, above what Orchard itself offers (S-018); locked apps hide theirs.
        val app = (hit.key as? AppKey)?.let { c.apps[it] }
        val locked = app != null && app.key in c.layout.locked
        val shortcuts by produceState(emptyList<ShortcutEntry>(), app, locked) {
            value = if (app == null || locked) emptyList() else withContext(Dispatchers.IO) { c.actions.shortcutsOf(app) }
        }
        val view = LocalView.current
        val rows = shortcuts.map { s ->
            MenuRow(s.label, icon = s.icon) {
                c.iconMenu = null
                val bounds = android.graphics.Rect(rect.left.toInt(), rect.top.toInt(), rect.right.toInt(), rect.bottom.toInt())
                val options = ActivityOptions.makeScaleUpAnimation(view, bounds.left, bounds.top, bounds.width(), bounds.height())
                c.actions.openShortcut(s, bounds, options.toBundle())
            }
        } + listOfNotNull(
            (hit.key as? WidgetKey)?.takeIf { c.layout.widgets[it]?.stack?.isNotEmpty() == true }?.let { key ->
                MenuRow(stringResource(R.string.widget_edit_stack), glyph = MenuGlyph.EditStack) { c.iconMenu = null; c.editingStack = key }
            },
            (hit.key as? WidgetKey)?.takeIf { c.layout.widgets[it]?.stack?.isNotEmpty() == true }?.let { key ->
                MenuRow(stringResource(R.string.widget_unstack), glyph = MenuGlyph.Unstack) { c.iconMenu = null; c.actions.unstack(key) }
            },
            (hit.key as? WidgetKey)?.let { c.layout.widgets[it] }?.takeIf { it.stack.isNotEmpty() }?.let { stack ->
                val key = hit.key
                MenuRow(stringResource(R.string.widget_smart_rotate), checked = stack.smartRotate, glyph = MenuGlyph.SmartRotate) {
                    c.iconMenu = null
                    c.actions.setSmartRotate(key, !stack.smartRotate)
                }
            },
            (hit.key as? WidgetKey)?.let { key ->
                MenuRow(stringResource(R.string.widget_remove), glyph = MenuGlyph.Remove, destructive = true) { c.iconMenu = null; c.removingWidget = key }
            },
            app?.let { MenuRow(stringResource(R.string.edit_icon), glyph = MenuGlyph.EditIcon) { c.iconMenu = null; c.editingIcon = it } },
            app?.let { MenuRow(stringResource(R.string.app_info), glyph = MenuGlyph.AppInfo) { c.iconMenu = null; c.actions.appInfo(it) } },
            app?.let {
                MenuRow(
                    stringResource(if (locked) R.string.app_lock_disable else R.string.app_lock_enable),
                    glyph = if (locked) MenuGlyph.BiometricsOff else MenuGlyph.Biometrics,
                ) {
                    c.iconMenu = null
                    c.actions.setAppLocked(it, !locked)
                }
            },
            MenuRow(stringResource(R.string.edit_home_screen), glyph = MenuGlyph.EditHomeScreen) { c.iconMenu = null; c.actions.startEditing() },
            app?.let {
                MenuRow(stringResource(R.string.remove_app), glyph = MenuGlyph.Remove, destructive = true) { c.iconMenu = null; c.removing = it }
            },
        )
        AnchoredMenu(rect, top = with(density) { safeTop.toPx() } + margin, bottom = geometry.dockTop) {
            GlassMenu(rows, look, metrics)
        }
    }
    c.removing?.let { app ->
        BackHandler { c.removing = null }
        // An alert waits for an answer: tapping outside it does nothing, as on iOS.
        Scrim { }
        RemoveAlert(
            app, look, metrics,
            onRemoveFromHome = { c.removing = null; c.actions.removeFromHome(app.key) },
            onUninstall = { c.removing = null; c.actions.uninstall(app) },
            onCancel = { c.removing = null },
            modifier = alertPlacement(),
        )
    }
    c.removingWidget?.let { key ->
        BackHandler { c.removingWidget = null }
        Scrim { }
        // Orchard's own widgets are named by Orchard, the others by their app (S-025).
        val label = c.layout.widgets[key]?.front?.let { widgetLabel(c, it) }.orEmpty()
        RemoveWidgetAlert(
            label, look, metrics,
            onRemove = { c.removingWidget = null; c.actions.removeWidget(key) },
            onCancel = { c.removingWidget = null },
            modifier = alertPlacement(),
        )
    }
    c.categoryMenu?.let { menu -> CategoryMenuOverlay(c, menu, look, metrics, safeTop) }
    if (c.editMenu) {
        Scrim { c.editMenu = false }
        BackHandler { c.editMenu = false }
        GlassMenu(
            listOf(
                MenuRow(stringResource(R.string.add_widget), glyph = MenuGlyph.AddWidget, onClick = { c.openWidgetGallery() }),
                MenuRow(stringResource(R.string.customize), glyph = MenuGlyph.Customize, onClick = { c.editMenu = false; c.actions.openCustomize() }),
                MenuRow(stringResource(R.string.edit_pages), glyph = MenuGlyph.EditPages, onClick = { c.openEditPages() }),
                MenuRow(stringResource(R.string.settings), glyph = MenuGlyph.Settings, onClick = c.actions.openSettings?.let { open -> { c.editMenu = false; open() } }),
            ),
            look, metrics,
            // Up from Edit, beside the page dots.
            Modifier.align(Alignment.BottomStart).padding(
                start = metrics.editButtonCenter - metrics.topButtonWidth / 2,
                bottom = metrics.pillBottom + metrics.dotsHeight + 8.dp,
            ),
        )
    }
}

/** iOS centers its alerts; One UI sets them at the bottom, above the navigation bar (S-062). */
@Composable
private fun BoxScope.alertPlacement(): Modifier =
    if (LocalOrchardTheme.current.alertLayout == AlertLayout.Bottom) {
        Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 12.dp)
    } else Modifier.align(Alignment.Center)
