package io.github.matguitarist.orchard.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

/** S-002: the tokens reproduce the iOS 27 frames measured in docs/METRICS.md. */
class HomeMetricsTest {
    private val ios = HomeMetrics(440f)
    private val pixel = HomeMetrics(352.65f)

    @Test fun onAnIphoneTheTokensAreTheMeasuredPoints() {
        // Icon image lefts measured at 34.7, 135.7, 236.3, 337.0 pt (Calendrier, Photos, Plans, News).
        listOf(34.7f, 135.7f, 236.3f, 337.0f).forEachIndexed { column, left ->
            assertEquals(left, ios.iconLeft(column).value, 0.5f)
        }
        // Second app row's image top is 108.7 pt below the first.
        assertEquals(108.7f, ios.iconTop(1).value, 0.1f)
        // A small widget is 176.7 pt square.
        assertEquals(176.7f, ios.widgetWidth(2).value, 0.2f)
        assertEquals(176.7f, ios.widgetHeight(2).value, 0.2f)
    }

    @Test fun theDockIconsSitCenteredInThePlatter() {
        // The platter's frame is y 821.7 to 939 on a 956 pt screen; icons are 68 pt, centered in it.
        val platterBottom = ios.dockBottomInset.value
        val iconBottom = ios.dockIconBottom.value
        assertEquals((ios.dockHeight.value - ios.iconSize.value) / 2, iconBottom - platterBottom, 0.1f)
        assertEquals(406f, 440f - 2 * ios.dockSideInset.value, 0.1f)
        // Two apps center at 172 and 268 pt.
        assertEquals(172f, ios.dockIconLeft(0, 2).value + ios.iconSize.value / 2, 0.1f)
        assertEquals(268f, ios.dockIconLeft(1, 2).value + ios.iconSize.value / 2, 0.1f)
    }

    @Test fun theGridIsSymmetric() {
        val right = 440f - (ios.iconLeft(3).value + ios.iconSize.value)
        assertEquals(ios.sideMargin.value, right, 0.5f)
    }

    @Test fun onThePixelEverythingScalesByWidth() {
        assertEquals(0.8015f, pixel.scale, 0.001f)
        assertEquals(54.5f, pixel.iconSize.value, 0.1f)
        assertEquals(87.1f, pixel.rowPitch.value, 0.1f)
        assertEquals(9.6f, pixel.labelFont.value, 0.05f)
    }

    @Test fun theDockRisesOffATallNavigationBar() {
        // A 24 dp gesture bar plus the 4 dp gap, less the 13.6 dp the dock already sits up.
        val lift = HomeMetrics.liftFor(352.65f, 24f)
        assertEquals(28f - 17f * 0.8015f, lift, 0.05f)
        val lifted = HomeMetrics(352.65f, lift)
        assertEquals(28f, lifted.dockBottomInset.value, 0.05f)
        assertEquals(pixel.pillBottom.value + lift, lifted.pillBottom.value, 0.05f)
        // The icons stay centered in the raised platter.
        assertEquals(lifted.dockIconBottom.value - lifted.dockBottomInset.value, pixel.dockIconBottom.value - pixel.dockBottomInset.value, 0.01f)
        // No bar, or a short one: iOS's 17 pt stays.
        assertEquals(0f, HomeMetrics.liftFor(352.65f, 0f), 0f)
    }
}
