package io.github.matguitarist.orchard.ui

import android.app.ActivityOptions
import android.app.WallpaperManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.orchard.data.DOCK_SLOTS
import io.github.matguitarist.orchard.data.FolderKey
import io.github.matguitarist.orchard.data.ItemKey
import io.github.matguitarist.orchard.data.LayoutPlanner
import io.github.matguitarist.orchard.data.Place
import io.github.matguitarist.orchard.data.ShortcutKey
import io.github.matguitarist.orchard.data.WallpaperScroll
import io.github.matguitarist.orchard.data.WidgetKey
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/**
 * One item where it sits: an app or a folder. [moves] null draws it inert, for the drag layer.
 */
@Composable
internal fun ItemIcon(
    c: HomeController,
    key: ItemKey,
    look: GlassLook,
    metrics: HomeMetrics,
    showLabel: Boolean,
    moves: ((ItemKey) -> List<CustomAccessibilityAction>)?,
    modifier: Modifier,
) {
    val live = moves != null
    val highlighted = c.drag?.let { it.armed && it.hover == key } == true
    when (key) {
        is AppKey -> {
            val app = c.apps[key] ?: return
            AppIcon(
                app, metrics,
                onOpen = if (c.editing || !live) null else c::open,
                showLabel = showLabel,
                modifier = modifier,
                jiggle = if (live) c.jiggleOf(key) else null,
                onRemove = if (c.editing && live) ({ c.removing = app }) else null,
                actions = moves?.invoke(key).orEmpty(),
                highlighted = highlighted,
            )
        }
        is ShortcutKey -> {
            val shortcut = c.shortcuts[key] ?: return
            val view = LocalView.current
            HomeIcon(
                label = shortcut.label,
                description = shortcut.label,
                metrics = metrics,
                onClick = if (c.editing || !live) null else ({ bounds ->
                    val options = ActivityOptions.makeScaleUpAnimation(view, bounds.left, bounds.top, bounds.width(), bounds.height())
                    c.actions.openShortcut(shortcut, bounds, options.toBundle())
                }),
                showLabel = showLabel,
                modifier = modifier,
                jiggle = if (live) c.jiggleOf(key) else null,
                // A shortcut goes without asking, as a bookmark does on iOS: nothing is uninstalled.
                onRemove = if (c.editing && live) ({ c.actions.removeShortcut(key) }) else null,
                removeLabel = stringResource(R.string.remove_badge, shortcut.label),
                actions = moves?.invoke(key).orEmpty(),
                highlighted = highlighted,
            ) { imageModifier ->
                val icon = shortcut.icon
                if (icon != null) Image(icon, contentDescription = null, modifier = imageModifier)
                else Box(imageModifier.background(Color.White))
            }
        }
        is WidgetKey -> WidgetItem(c, key, look, metrics, live, modifier, moves?.invoke(key).orEmpty(), showLabel = showLabel)
        is FolderKey -> {
            val folder = c.shown.folders[key] ?: c.layout.folders[key] ?: return
            FolderIcon(
                folder, c.apps, look, metrics,
                onOpen = if (live) ({ _ -> c.topLeftOf(key, c.shown)?.let { c.openFolder(key, it) } }) else null,
                showLabel = showLabel,
                modifier = modifier,
                jiggle = if (live) c.jiggleOf(key) else null,
                actions = moves?.invoke(key).orEmpty(),
                highlighted = highlighted,
            )
        }
    }
}

/** TalkBack's move actions in edit mode: to the dock, to each other page, to a new page. */
@Composable
internal fun rememberAccessibilityMoves(c: HomeController): (ItemKey) -> List<CustomAccessibilityAction> {
    val context = LocalContext.current
    val moveToDock = stringResource(R.string.move_to_dock)
    val moveToNewPage = stringResource(R.string.move_to_new_page)
    return { key ->
        val layout = c.layout
        val item = layout.items.firstOrNull { it.key == key }
        if (!c.editing || item == null) emptyList() else buildList {
            if (item.place !is Place.Dock && key !is WidgetKey && layout.dock.size < DOCK_SLOTS) {
                add(CustomAccessibilityAction(moveToDock) { c.actions.move(key, Place.Dock(layout.dock.size)) })
            }
            for (page in 0 until layout.pageCount) {
                if ((item.place as? Place.Cell)?.page == page) continue
                add(CustomAccessibilityAction(context.getString(R.string.move_to_page, page + 1)) {
                    c.actions.move(key, LayoutPlanner.firstFreeCell(layout, page))
                })
            }
            add(CustomAccessibilityAction(moveToNewPage) { c.actions.move(key, Place.Cell(layout.pageCount, 0, 0)) })
        }
    }
}

/**
 * Tells Android where the wallpaper is, for a live wallpaper or the system's own drawing: centered, as on iOS,
 * or following the pages when Settings says so (S-046).
 */
@Composable
internal fun ReportWallpaperOffsets(pager: PagerState, pan: Boolean) {
    val view = LocalView.current
    val context = LocalContext.current
    LaunchedEffect(pager, pan) {
        val manager = WallpaperManager.getInstance(context)
        androidx.compose.runtime.snapshotFlow { pager.pageCount to pager.currentPage + pager.currentPageOffsetFraction }
            .collect { (pages, position) ->
                manager.setWallpaperOffsetSteps(if (pan) WallpaperScroll.step(pages) else 0f, 1f)
                view.windowToken?.let { manager.setWallpaperOffsets(it, WallpaperScroll.of(position, pages, pan), 0.5f) }
            }
    }
}
