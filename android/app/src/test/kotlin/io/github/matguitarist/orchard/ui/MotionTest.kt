package io.github.matguitarist.orchard.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTest {
    @Test fun removeAnimationsIsAZeroScale() {
        assertTrue(Motion.removed(0f))
        assertFalse(Motion.removed(1f))
        assertFalse(Motion.removed(0.5f))
    }

    @Test fun fadesRunAtFullSpeedWhateverTheSystemScale() {
        assertEquals(1f, Motion.Unscaled.scaleFactor, 0f)
    }
}
