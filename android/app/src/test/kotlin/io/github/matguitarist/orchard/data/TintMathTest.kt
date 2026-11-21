package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TintMathTest {
    private fun near(expected: Int, actual: Int, tolerance: Int = 2) {
        for (shift in listOf(16, 8, 0)) {
            val e = (expected shr shift) and 0xFF; val a = (actual shr shift) and 0xFF
            assertTrue("expected %08x, got %08x".format(expected, actual), kotlin.math.abs(e - a) <= tolerance)
        }
    }

    @Test fun hueAndSaturationRoundTrip() {
        for (color in listOf(0xFFFF0000.toInt(), 0xFF6FA8FF.toInt(), 0xFF40FF80.toInt(), 0xFFFFFFFF.toInt())) {
            val (h, s) = TintMath.hueSat(color)
            near(color, TintMath.fromHueSat(h, s))
        }
        assertEquals(120f, TintMath.hueSat(0xFF00FF00.toInt()).first, 0.5f)
    }

    @Test fun aDarkWallpaperColorBecomesItsBrightHue() {
        near(0xFF0000FF.toInt(), TintMath.normalized(0xFF000033.toInt()))
    }

    @Test fun thePreviewTurnsTheOldTintIntoTheNewOne() {
        val blue = 0xFF6FA8FF.toInt()
        // The same tint: nothing changes.
        near(blue, TintMath.apply(TintMath.previewMatrix(blue, blue), blue))
        // Blue to orange: the preview's color is orange-ish (red the strongest channel, blue the weakest).
        val orange = TintMath.fromHueSat(30f, 0.6f)
        val p = TintMath.apply(TintMath.previewMatrix(blue, orange), blue)
        assertTrue((p shr 16 and 0xFF) > (p and 0xFF))
        // Less saturation: closer to gray.
        val pale = TintMath.apply(TintMath.previewMatrix(blue, TintMath.fromHueSat(TintMath.hueSat(blue).first, 0.1f)), blue)
        assertTrue(TintMath.hueSat(pale).second < TintMath.hueSat(blue).second)
    }
}
