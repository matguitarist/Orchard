package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IconColorsTest {
    private val white = 0xFFFFFFFF.toInt()
    private val red = 0xFFFF0000.toInt()
    private val tint = 0xFF6FA8FF.toInt()

    @Test fun darkDarkensThePlate() {
        for (plate in listOf(white, red, 0xFF34C759.toInt())) {
            val dark = IconColors.darkPlate(plate)
            assertTrue(IconColors.luminance(dark) < 0.2f)
            assertEquals(0xFF, IconColors.alpha(dark))
        }
        // A trace of the plate's color stays: a red plate stays reddish.
        val r = IconColors.darkPlate(red)
        assertTrue((r shr 16 and 0xFF) > (r and 0xFF))
    }

    @Test fun tintedIsTheMaskTimesTheTint() {
        // A monochrome layer's mask: the tint, as opaque as the mask.
        assertEquals(0x80 shl 24 or (tint and 0xFFFFFF), IconColors.tintMask(0x80FFFFFF.toInt(), tint))
        // A generated one: a white glyph is the tint itself; a black one is a darker tint, not black.
        assertEquals(tint, IconColors.tintGlyph(white, tint))
        val dark = IconColors.tintGlyph(0xFF000000.toInt(), tint)
        assertTrue(IconColors.luminance(dark) in 0.1f..IconColors.luminance(tint))
        // The plate: deep in dark, pale in light.
        assertTrue(IconColors.luminance(IconColors.tintedPlate(tint, dark = true)) < 0.15f)
        assertTrue(IconColors.luminance(IconColors.tintedPlate(tint, dark = false)) > 0.85f)
    }

    @Test fun clearIsAWhiteGlyph() {
        val p = IconColors.clearGlyph(red)
        assertEquals(0xFFFFFF, p and 0xFFFFFF)
        assertTrue(IconColors.alpha(p) in 1..254)
        assertEquals(0, IconColors.alpha(IconColors.clearGlyph(0)))
        assertEquals(white, IconColors.clearMask(white))
    }

    @Test fun theDarkLookIsAlwaysDarkAndAutoFollowsThePhone() {
        assertTrue(IconStyle(look = IconLook.Dark).darkIcons(systemDark = false))
        assertFalse(IconStyle(appearance = IconAppearance.Light).darkIcons(systemDark = true))
        assertTrue(IconStyle(look = IconLook.Tinted, appearance = IconAppearance.Auto).darkIcons(systemDark = true))
        assertFalse(IconStyle(look = IconLook.Clear, appearance = IconAppearance.Auto).darkIcons(systemDark = false))
    }
}
