package io.github.matguitarist.orchard.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.data.Grid

/**
 * The iOS 27 Home Screen measurements (docs/METRICS.md), in iOS points, scaled to this screen:
 * every length is points × (screen width in dp ÷ 440).
 * [bottomLift] (dp) raises the dock and the pill off Android's navigation bar, which is taller than
 * iOS's home indicator: on a Pixel the gesture handle sat on the dock's lower rim.
 * [grid] is Settings › Home Screen Grid: 4 by 6 gives iOS's measurements; five columns shrink the icons,
 * and seven rows share the height between the grid's top and the page dots ([screenHeightDp], [safeTopDp]).
 */
class HomeMetrics(
    screenWidthDp: Float,
    val bottomLift: Float = 0f,
    val grid: Grid = Grid.Default,
    screenHeightDp: Float = 0f,
    safeTopDp: Float = 0f,
) {
    val scale: Float = screenWidthDp / IOS_WIDTH

    private fun pt(points: Float): Dp = (points * scale).dp

    private val iconPt = if (grid.columns > 4) ICON * FIVE_COLUMN_ICON else ICON
    private val pitchPt = if (grid.columns > 4) (IOS_WIDTH - 2 * FIVE_COLUMN_MARGIN - iconPt) / (grid.columns - 1) else COLUMN_PITCH
    val iconSize: Dp = pt(iconPt)
    val columnPitch: Dp = pt(pitchPt)
    /** Whatever the columns leave, split evenly: 34.85 pt on iOS. */
    val sideMargin: Dp = pt((IOS_WIDTH - (grid.columns - 1) * pitchPt - iconPt) / 2)
    val gridTopBelowSafeArea: Dp = pt(32f)
    /** 3 pt on iOS; 7 pt here, where the names sat too close under the icons. */
    val labelGap: Dp = pt(7f)
    val labelHeight: Dp = pt(19.7f)
    val labelFont: TextUnit = (if (grid.columns > 4) 11f else 12f).let { (it * scale).sp }

    /** Corner radius of the continuous icon shape. */
    val iconCorner: Dp = pt(iconPt * ICON_CORNER_RATIO)

    val pillWidth: Dp = pt(104f)
    val pillHeight: Dp = pt(30f)
    /** 28 pt on iOS, less [PILL_DROP]: the page dots sit lower, with edit mode's Edit and Done beside them. */
    val pillAboveDock: Dp = pt(28f - PILL_DROP)
    /** From the pill's bottom to the screen's bottom edge: dock 17 + 117.3, then [pillAboveDock]. */
    val pillBottom: Dp = pt(17f + DOCK_HEIGHT) + pillAboveDock + bottomLift.dp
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
    /** Glass capsule buttons: 68 × 28 pt. Edit Pages' Done sits top right, as iOS's top bar: lefts at 52.3 and 319.7 pt. */
    val topButtonWidth: Dp = pt(68f)
    val topButtonHeight: Dp = pt(28f)
    val topButtonRight: Dp = pt(IOS_WIDTH - 319.7f - 68f)
    /**
     * Edit mode's Edit and Done sit beside the page dots, closer to the thumb than iOS's top bar, each centered
     * under the dock's outer column: this far from the screen's side. Room for 11 pages of dots between them.
     */
    val editButtonCenter: Dp = pt(IOS_WIDTH / 2 - 1.5f * 96f)
    /** Glass menus: rows 44 pt high, 250 pt wide (by eye from 03-icon-menu). */
    val menuWidth: Dp = pt(250f)
    val menuRow: Dp = pt(44f)
    val menuCorner: Dp = pt(26f)
    /** Alerts: 300 pt wide with 34 pt corners (by eye). */
    val alertWidth: Dp = pt(300f)
    val alertCorner: Dp = pt(34f)
    /**
     * 108.67 pt on iOS. More rows than 6 share what's between the grid's top and the page dots, leaving
     * [ROW_GAP] under the last name; never more than iOS's pitch.
     */
    val rowPitch: Dp = if (grid.rows <= 6 || screenHeightDp <= 0f) pt(ROW_PITCH) else {
        val room = screenHeightDp - safeTopDp - gridTopBelowSafeArea.value - pillBottom.value - dotsHeight.value
        val last = iconSize.value + labelGap.value + labelHeight.value + pt(ROW_GAP).value
        minOf(pt(ROW_PITCH).value, (room - last) / (grid.rows - 1)).dp
    }

    /** Dock icons: 68 pt images 96 pt apart, centered, vertically centered in the 117.3 pt dock frame. */
    val dockIconPitch: Dp = pt(96f)
    /** From the dock icon's bottom to the screen's bottom edge: 956 − (821.7 + (117.3 + 68) ÷ 2). */
    val dockIconBottom: Dp = pt(41.65f + (ICON - iconPt) / 2) + bottomLift.dp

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
    /** A small widget is square, as on iOS, unless the rows are too close for it (seven rows). */
    fun widgetHeight(rows: Int): Dp {
        val byRows = rowPitch * (rows - 1) + iconSize + pt(2 * WIDGET_OUTSET)
        return if (rows == 2) minOf(widgetWidth(2), byRows) else byRows
    }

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
        const val ROW_PITCH = 108.67f
        /** Five columns: icons at 86 % of iOS's, 26 pt from the sides, as the Pixel's five-column grid. */
        const val FIVE_COLUMN_ICON = 0.86f
        const val FIVE_COLUMN_MARGIN = 26f
        const val ROW_GAP = 8f
        /** How much lower than iOS the pill and page dots sit (and seven rows start). */
        const val PILL_DROP = 14f

        /** How far to raise the dock so its bottom clears the navigation bar by [NAV_GAP] dp. */
        fun liftFor(screenWidthDp: Float, navBarDp: Float): Float =
            (navBarDp + NAV_GAP - 17f * screenWidthDp / IOS_WIDTH).coerceAtLeast(0f)
        const val NAV_GAP = 4f
    }
}
