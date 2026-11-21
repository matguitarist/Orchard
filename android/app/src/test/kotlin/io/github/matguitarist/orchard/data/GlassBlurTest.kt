package io.github.matguitarist.orchard.data

import io.github.matguitarist.orchard.system.GlassBlur
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassBlurTest {
    private fun gray(v: Int) = (0xFF shl 24) or (v shl 16) or (v shl 8) or v

    @Test fun aFlatImageStaysFlat() {
        val px = IntArray(12 * 9) { gray(120) }
        GlassBlur.gaussian(px, 12, 9, 3f)
        assertArrayEquals(IntArray(12 * 9) { gray(120) }, px)
    }

    @Test fun aHardEdgeSoftensAndKeepsItsAverage() {
        val w = 40
        val px = IntArray(w) { if (it < w / 2) gray(0) else gray(200) }
        GlassBlur.gaussian(px, w, 1, 4f)
        val values = px.map { it and 0xFF }
        assertEquals(0, values.first())
        assertEquals(200, values.last())
        assertTrue(values[w / 2 - 1] in 60..140 && values[w / 2] in 60..140)
        assertTrue(values.zipWithNext().all { (a, b) -> b >= a })
        assertEquals(0xFF, px[w / 2] ushr 24)
    }
}
