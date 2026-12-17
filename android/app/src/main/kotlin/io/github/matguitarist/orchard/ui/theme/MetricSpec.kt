package io.github.matguitarist.orchard.ui.theme

/**
 * A style's reference phone, in its own points (S-059). [HomeMetrics] scales every length by
 * screen width in dp ÷ [referenceWidth]. The iOS numbers are the iOS 27 measurements in docs/METRICS.md.
 */
class MetricSpec(
    /** The reference screen's width in points: 440 for the iPhone 18 Pro Max. */
    val referenceWidth: Float,
    /** An app icon's image, in points. */
    val icon: Float,
    /** The icon's corner radius over its side. */
    val iconCornerRatio: Float,
    /** From one icon's left edge to the next. */
    val columnPitch: Float,
    /** From one row's icon top to the next. */
    val rowPitch: Float,
    /** The dock platter's height. */
    val dockHeight: Float,
    /** The dock's corner radius. */
    val dockCorner: Float,
    /** How far the dock sits from the screen's sides and bottom. */
    val dockInset: Float,
    /** How far a widget reaches past its first icon's edges. */
    val widgetOutset: Float,
    /** Five columns: icons at this share of [icon] ... */
    val fiveColumnIcon: Float,
    /** ... with this margin at the sides. */
    val fiveColumnMargin: Float,
    /** Room left under the last name when seven rows share the height. */
    val rowGap: Float,
    /** How much lower than the reference the pill and page dots sit. */
    val pillDrop: Float,
    /** From one dock app's center to the next. */
    val dockIconPitch: Float,
    /** From the safe area's bottom to the first row's icon top. */
    val gridTop: Float,
    /** A search bar under the dock, this high (Pixel, S-065); 0 for none. */
    val searchBar: Float = 0f,
    /** From the screen's bottom (above the navigation bar) to the search bar. */
    val searchBarInset: Float = 0f,
    /** The names under the icons, in points: 12 on iOS. */
    val labelSize: Float = 12f,
) {
    companion object {
        val Ios = MetricSpec(
            referenceWidth = 440f,
            icon = 68f,
            iconCornerRatio = 0.2237f,
            // From the first image's left edge (34.7) to the fourth's (337.0), over 3.
            columnPitch = 100.77f,
            rowPitch = 108.67f,
            // The dock platter, measured from its rim in 01-home.png: 406 × 117.3 pt, 17 pt from the sides and the bottom.
            dockHeight = 117.3f,
            // Continuous-corner radius that fits the dock rim in 01-home.png: its curve spans about 46 pt.
            dockCorner = 30f,
            dockInset = 17f,
            widgetOutset = 3.97f,
            // Five columns: icons at 86 % of iOS's, 26 pt from the sides, as the Pixel's five-column grid.
            fiveColumnIcon = 0.86f,
            fiveColumnMargin = 26f,
            rowGap = 8f,
            pillDrop = 14f,
            // Dock icons: 68 pt images 96 pt apart, centered.
            dockIconPitch = 96f,
            gridTop = 32f,
        )

        /**
         * One UI 7 and 8 on a 412 dp Galaxy, by eye from Samsung's published screens (S-061): 60 dp icons 100 dp apart,
         * rows 110 dp apart, no dock platter, page dots just above the dock's apps.
         */
        val OneUi = MetricSpec(
            referenceWidth = 412f,
            icon = 60f,
            iconCornerRatio = 0.3f,
            columnPitch = 100f,
            // Six rows end above the dots on a 892 dp Pixel 7 Pro (OneUiThemeTest).
            rowPitch = 110f,
            dockHeight = 96f,
            dockCorner = 28f,
            dockInset = 8f,
            widgetOutset = 4f,
            fiveColumnIcon = 0.86f,
            fiveColumnMargin = 18f,
            rowGap = 8f,
            // The dots sit 4 points above the dock, rather than iOS's 28 less 14.
            pillDrop = 24f,
            // The dock's apps sit in the grid's columns.
            dockIconPitch = 100f,
            gridTop = 24f,
        )

        /**
         * Android 16's Pixel Launcher, measured from its screenshots on the owner's Pixel 7 Pro (412 dp) on 2026-12-16
         * (S-065): round icons 61 dp across, 97 apart, 14 sp names, the date over the first page, no dock platter, and a
         * 50 dp search bar 48 dp from the bottom, 23 dp under the dock's icons. Icons at 58 and names at 13 here, so six
         * rows still fit; with five, rows sit 112 apart as the Pixel's.
         */
        val Pixel = MetricSpec(
            referenceWidth = 412f,
            icon = 58f,
            iconCornerRatio = 0.5f,
            columnPitch = 97f,
            // Pixel's five rows; six share what's left (HomeMetrics.rowPitch).
            rowPitch = 112f,
            dockHeight = 80f,
            dockCorner = 0f,
            // The dock's icons end 23 above the search bar: 44 + 50 + 23 − (80 − 58) ÷ 2.
            dockInset = 106f,
            widgetOutset = 4f,
            fiveColumnIcon = 0.88f,
            fiveColumnMargin = 20f,
            rowGap = 8f,
            // The dots show only while the pages move, just over the dock; edit mode's Edit and Done clear its icons.
            pillDrop = 32f,
            dockIconPitch = 97f,
            gridTop = 72f,
            searchBar = 50f,
            searchBarInset = 44f,
            labelSize = 13f,
        )

        /**
         * Nothing OS 3 (412 dp), by eye from Nothing's published screens (S-066): round icons in black and white, no
         * dock platter, page dots above the dock.
         */
        val Nothing = MetricSpec(
            referenceWidth = 412f,
            icon = 58f,
            iconCornerRatio = 0.5f,
            columnPitch = 98f,
            rowPitch = 108f,
            dockHeight = 96f,
            dockCorner = 0f,
            dockInset = 8f,
            widgetOutset = 4f,
            fiveColumnIcon = 0.86f,
            fiveColumnMargin = 18f,
            rowGap = 8f,
            pillDrop = 24f,
            dockIconPitch = 98f,
            gridTop = 28f,
        )
    }
}
