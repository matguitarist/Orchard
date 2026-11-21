package io.github.matguitarist.orchard.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.matguitarist.orchard.data.COLUMNS
import io.github.matguitarist.orchard.data.DOCK_SLOTS
import io.github.matguitarist.orchard.data.ROWS
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import kotlin.math.abs
import kotlin.math.roundToInt

/** Where things are on screen, in pixels from the window's top-left, for hit tests and drops (S-007). */
class HomeGeometry(
    val metrics: HomeMetrics,
    private val density: Density,
    safeTop: Dp,
    val width: Float,
    val height: Float,
) {
    private fun Dp.px() = with(density) { toPx() }

    val icon = metrics.iconSize.px()
    val gridTop = (safeTop + metrics.gridTopBelowSafeArea).px()
    val dockTop = height - (metrics.dockBottomInset + metrics.dockHeight).px()
    val pillTop = height - (metrics.pillBottom + metrics.dotsHeight).px()
    /** How close to a side edge a dragged icon must be held to turn the page. */
    val edge = metrics.iconSize.px() * 0.45f
    private val badgeReach = with(density) { BADGE_TOUCH.toPx() } / 2

    /** An icon image's top-left on a page. */
    fun cellIcon(x: Int, y: Int) = Offset(metrics.iconLeft(x).px(), gridTop + metrics.iconTop(y).px())

    /** A dock icon's top-left when the dock holds [count] apps. */
    fun dockIcon(slot: Int, count: Int) = Offset(metrics.dockIconLeft(slot, count).px(), height - metrics.dockIconBottom.px() - icon)

    fun iconRect(topLeft: Offset) = Rect(topLeft, Size(icon, icon))

    val columnPitch = metrics.columnPitch.px()
    val rowPitch = metrics.rowPitch.px()
    fun widgetWidth(columns: Int) = metrics.widgetWidth(columns).px()
    fun widgetHeight(rows: Int) = metrics.widgetHeight(rows).px()

    /** Where a widget's "–" sits (S-023): just inside its frame's top-left corner. */
    fun widgetBadgeCenter(widget: Rect) = widget.topLeft + Offset(metrics.widgetCorner.px() * WIDGET_BADGE_INSET, metrics.widgetCorner.px() * WIDGET_BADGE_INSET)

    fun nearWidgetBadge(point: Offset, widget: Rect): Boolean {
        val c = widgetBadgeCenter(widget)
        return abs(point.x - c.x) <= badgeReach && abs(point.y - c.y) <= badgeReach
    }

    /** A widget's resize handle (S-022): its bottom-right corner, a finger wide. */
    fun nearHandle(point: Offset, widget: Rect): Boolean {
        val corner = widget.bottomRight - Offset(metrics.widgetCorner.px() * 0.3f, metrics.widgetCorner.px() * 0.3f)
        return abs(point.x - corner.x) <= badgeReach && abs(point.y - corner.y) <= badgeReach
    }

    /** What a long press or a drag can grab: an icon's image, or a widget's whole frame (S-021). */
    fun itemRect(topLeft: Offset, columns: Int, rows: Int): Rect {
        if (columns == 1 && rows == 1) return iconRect(topLeft)
        val outset = metrics.widgetOutset.px()
        return Rect(topLeft - Offset(outset, outset), Size(metrics.widgetWidth(columns).px(), metrics.widgetHeight(rows).px()))
    }

    /** The "–" badge's center for an icon at [topLeft]: 3.3 pt inside its top-left corner. */
    fun badgeCenter(topLeft: Offset) = topLeft + Offset(metrics.badgeInset.px(), metrics.badgeInset.px())

    fun nearBadge(point: Offset, topLeft: Offset): Boolean {
        val c = badgeCenter(topLeft)
        return abs(point.x - c.x) <= badgeReach && abs(point.y - c.y) <= badgeReach
    }

    /** The cell whose icon is nearest an icon centered at [center]. */
    fun cellNear(center: Offset): Pair<Int, Int> {
        val x = ((center.x - metrics.iconLeft(0).px() - icon / 2) / metrics.columnPitch.px()).roundToInt()
        val y = ((center.y - gridTop - icon / 2) / metrics.rowPitch.px()).roundToInt()
        return x.coerceIn(0, COLUMNS - 1) to y.coerceIn(0, ROWS - 1)
    }

    fun overDock(center: Offset) = center.y > dockTop

    /** The dock slot nearest [x] when the dock will hold [count] apps. */
    fun dockSlotNear(x: Float, count: Int): Int {
        val n = count.coerceIn(1, DOCK_SLOTS)
        return (0 until n).minBy { abs(dockIcon(it, n).x + icon / 2 - x) }
    }

    /** The top bar and the pill: taps there belong to their buttons, not to the wallpaper. */
    fun inChrome(point: Offset) = point.y < gridTop || (point.y > pillTop && point.y < dockTop)

    companion object {
        val BADGE_TOUCH = 48.dp
        /** A widget's badge center, in corner radii from its frame's top-left. */
        const val WIDGET_BADGE_INSET = 0.35f
    }
}
