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

    /** A [size]² icon with an opaque [side]² square of [rgb] centered in it, clear around it. */
    private fun tile(size: Int, side: Int, rgb: Int = 0xFFFFFF): IntArray {
        val from = (size - side) / 2
        return IntArray(size * size) { i ->
            val x = i % size; val y = i / size
            if (x in from until from + side && y in from until from + side) opaque(rgb) else clear
        }
    }

    @Test fun aPacksTileIsFoundInsideItsMargin() {
        // An iOS-style pack icon: a 40 px tile in a 48 px square. Orchard scales the tile up to fill the shape.
        assertEquals(listOf(4, 4, 44, 44), IconPlate.tile(tile(48, 40), 48, 48)?.toList())
        assertEquals(listOf(0, 0, 48, 48), IconPlate.tile(tile(48, 48), 48, 48)?.toList())
    }

    @Test fun aGlyphOrARingIsNotATile() {
        // Too small: a glyph meant to sit small.
        assertEquals(null, IconPlate.tile(tile(48, 20), 48, 48))
        // Hollow in the middle: an outline, not a filled tile.
        val ring = tile(48, 40).also { px -> for (y in 14 until 34) for (x in 14 until 34) px[y * 48 + x] = clear }
        assertEquals(null, IconPlate.tile(ring, 48, 48))
        assertEquals(null, IconPlate.tile(IntArray(48 * 48), 48, 48))
    }
}
