package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IconPlateTest {
    private val clear = 0
    private fun opaque(rgb: Int) = (0xFF shl 24) or rgb

    /** A [size]² icon: a disc of [edge] with [inside] in the middle, clear around it. */
    private fun disc(size: Int, edge: Int, inside: Int): IntArray {
        val c = (size - 1) / 2f
        return IntArray(size * size) { i ->
            val x = i % size; val y = i / size
            val d = kotlin.math.hypot(x - c, y - c)
            when {
                d > size / 2f - 0.5f -> clear
                d > size / 4f -> opaque(edge)
                else -> opaque(inside)
            }
        }
    }

    @Test fun thePlateTakesTheColorOfTheIconsEdge() {
        // A white round icon with a red logo: the plate is white, so no white ring shows on a colored plate.
        assertEquals(opaque(0xFFFFFF), IconPlate.color(disc(48, 0xFFFFFF, 0xFF0000), 48, 48))
        assertEquals(opaque(0x2040C0), IconPlate.color(disc(48, 0x2040C0, 0xFFFFFF), 48, 48))
    }

    @Test fun aSquareIconNeedsNoPlate() {
        val square = IntArray(48 * 48) { opaque(0x336699) }
        assertTrue(IconPlate.fillsSquare(square, 48, 48))
        assertFalse(IconPlate.fillsSquare(disc(48, 0xFFFFFF, 0), 48, 48))
    }

    @Test fun anEmptyIconGetsAWhitePlate() {
        assertEquals(opaque(0xFFFFFF), IconPlate.color(IntArray(16 * 16), 16, 16))
    }
}
