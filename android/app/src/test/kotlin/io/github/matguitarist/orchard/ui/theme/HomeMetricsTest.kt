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
}
