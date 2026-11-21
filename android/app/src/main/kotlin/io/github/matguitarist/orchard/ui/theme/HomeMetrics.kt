package io.github.matguitarist.orchard.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The iOS 27 Home Screen measurements (docs/METRICS.md), in iOS points, scaled to this screen:
 * every length is points × (screen width in dp ÷ 440).
 * [bottomLift] (dp) raises the dock and the pill off Android's navigation bar, which is taller than
 * iOS's home indicator: on a Pixel the gesture handle sat on the dock's lower rim.
 */
class HomeMetrics(screenWidthDp: Float, val bottomLift: Float = 0f) {
    val scale: Float = screenWidthDp / IOS_WIDTH

    private fun pt(points: Float): Dp = (points * scale).dp

    val iconSize: Dp = pt(ICON)
    val columnPitch: Dp = pt(COLUMN_PITCH)
    /** Whatever the 4 columns leave, split evenly: 34.85 pt on iOS. */
    val sideMargin: Dp = pt((IOS_WIDTH - 3 * COLUMN_PITCH - ICON) / 2)
    val rowPitch: Dp = pt(108.67f)
    val gridTopBelowSafeArea: Dp = pt(32f)
    val labelGap: Dp = pt(3f)
    val labelHeight: Dp = pt(19.7f)
    val labelFont: TextUnit = (12f * scale).sp

    /** Corner radius of the continuous icon shape. */
    val iconCorner: Dp = pt(68f * ICON_CORNER_RATIO)

    val pillWidth: Dp = pt(104f)
    val pillHeight: Dp = pt(30f)
    val pillAboveDock: Dp = pt(28f)
    /** From the pill's bottom to the screen's bottom edge: dock 17 + 117.3, then the 28 pt gap. */
    val pillBottom: Dp = pt(17f + DOCK_HEIGHT + 28f) + bottomLift.dp
    val pillGlyph: Dp = pt(11.3f)
    val pillGap: Dp = pt(4f)
    /** Page dots: 35 pt high, measured; dot size and spacing by eye, check in S-007's edit-mode shots. */
    val dotsHeight: Dp = pt(35f)
    val dotSize: Dp = pt(7f)
    val dotGap: Dp = pt(9f)
    private val dotsPadding: Dp = pt(13f)
    fun dotsWidth(pages: Int): Dp = dotSize * pages + dotGap * (pages - 1).coerceAtLeast(0) + dotsPadding * 2
    /** The dock platter, measured from its rim in 01-home.png: 406 × 117.3 pt, 17 pt from the sides and the bottom. */
    val dockHeight: Dp = pt(DOCK_HEIGHT)
    val dockSideInset: Dp = pt(17f)
    val dockBottomInset: Dp = pt(17f) + bottomLift.dp
    /** Blur of the glass, by eye against the reference. */
    val glassBlur: Dp = pt(14f)
    /** The clearer glass of the dock, the pill and Clear icons, which shows the lensing (S-036), by eye against 01-home. */
    val clearGlass: Dp = pt(4f)
    val deleteBadge: Dp = pt(26f)
    /** The red notification count (S-041): 24 pt high, 16 pt figures, by eye from iOS. */
    val notificationBadge: Dp = pt(24f)
    val notificationBadgeFont: TextUnit = (16f * scale).sp
    /** The badge's center sits this far inside the icon image's top-left corner. */
    val badgeInset: Dp = pt(3.3f)
    /** Edit mode's top buttons: 68 × 28 pt capsules, lefts at 52.3 and 319.7 pt. */
    val topButtonWidth: Dp = pt(68f)
    val topButtonHeight: Dp = pt(28f)
    val topButtonLeft: Dp = pt(52.3f)
    val topButtonRight: Dp = pt(IOS_WIDTH - 319.7f - 68f)
    /** Glass menus: rows 44 pt high, 250 pt wide (by eye from 03-icon-menu). */
    val menuWidth: Dp = pt(250f)
    val menuRow: Dp = pt(44f)
    val menuCorner: Dp = pt(26f)
    /** Alerts: 300 pt wide with 34 pt corners (by eye). */
    val alertWidth: Dp = pt(300f)
    val alertCorner: Dp = pt(34f)
    /** Dock icons: 68 pt images 96 pt apart, centered, vertically centered in the 117.3 pt dock frame. */
    val dockIconPitch: Dp = pt(96f)
    /** From the dock icon's bottom to the screen's bottom edge: 956 − (821.7 + (117.3 + 68) ÷ 2). */
    val dockIconBottom: Dp = pt(41.65f) + bottomLift.dp

    /** Left edge of the dock icon in [slot] when the dock holds [count] apps. */
    fun dockIconLeft(slot: Int, count: Int): Dp =
        pt(IOS_WIDTH / 2) + dockIconPitch * (slot - (count - 1) / 2f) - iconSize / 2

    /** Left edge of a cell's icon image, from the screen's left edge. */
    fun iconLeft(column: Int): Dp = sideMargin + columnPitch * column

    /** Top edge of a cell's icon image, from the grid's top. */
    fun iconTop(row: Int): Dp = rowPitch * row

    /** A widget covering [columns] × [rows] cells, iOS's rule: pitch × (n − 1) + icon + 2 × 3.97 pt. */
    fun widgetWidth(columns: Int): Dp = columnPitch * (columns - 1) + iconSize + pt(2 * WIDGET_OUTSET)
    /** How far a widget reaches past its first icon's edges, and its corner radius (by eye from 01-home). */
    val widgetOutset: Dp = pt(WIDGET_OUTSET)
    val widgetCorner: Dp = pt(22f)
    fun widgetHeight(rows: Int): Dp = if (rows == 2) widgetWidth(2) else rowPitch * (rows - 1) + iconSize + pt(2 * WIDGET_OUTSET)

    companion object {
        const val IOS_WIDTH = 440f
        const val ICON_CORNER_RATIO = 0.2237f
        const val WIDGET_OUTSET = 3.97f
        const val DOCK_HEIGHT = 117.3f
        /** Continuous-corner radius that fits the dock rim in 01-home.png: its curve spans about 46 pt. */
        const val DOCK_CORNER = 30f
        const val ICON = 68f
        /** From the first image's left edge (34.7) to the fourth's (337.0), over 3. */
        const val COLUMN_PITCH = 100.77f

        /** How far to raise the dock so its bottom clears the navigation bar by [NAV_GAP] dp. */
        fun liftFor(screenWidthDp: Float, navBarDp: Float): Float =
            (navBarDp + NAV_GAP - 17f * screenWidthDp / IOS_WIDTH).coerceAtLeast(0f)
        const val NAV_GAP = 4f
    }
}
