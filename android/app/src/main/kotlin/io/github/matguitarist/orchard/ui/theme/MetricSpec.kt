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
        )
    }
}
