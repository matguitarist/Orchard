package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassStrengthTest {
    @Test fun theMiddleIsTodaysGlass() {
        assertEquals(1f, GlassStrength.blurScale(GlassStrength.DEFAULT), 0f)
        assertEquals(1f, GlassStrength.tintScale(GlassStrength.DEFAULT), 0f)
    }

    @Test fun clearIsLighterAndTintedHeavier() {
        assertTrue(GlassStrength.blurScale(0f) < 1f && GlassStrength.blurScale(1f) > 1f)
        assertTrue(GlassStrength.tintScale(0f) < 1f && GlassStrength.tintScale(1f) > 1f)
    }

    @Test fun itGrowsSteadily() {
        val values = (0..20).map { GlassStrength.blurScale(it / 20f) }
        assertTrue(values.zipWithNext().all { (a, b) -> b > a })
    }

    @Test fun outOfRangeIsClamped() {
        assertEquals(GlassStrength.blurScale(0f), GlassStrength.blurScale(-1f), 0f)
        assertEquals(GlassStrength.tintScale(1f), GlassStrength.tintScale(3f), 0f)
    }

    @Test fun stepsAreTwentieths() {
        assertEquals(0.35f, GlassStrength.step(0.34f), 0.0001f)
        assertEquals(1f, GlassStrength.step(1.2f), 0f)
    }
}
