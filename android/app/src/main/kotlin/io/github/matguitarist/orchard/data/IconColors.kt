package io.github.matguitarist.orchard.data

import kotlin.math.roundToInt

/**
 * The color math of the looks (S-032), on ARGB pixels so tests can check it. The renderer maps whole layers
 * through these.
 */
object IconColors {
    /** Dark's plate: almost black, keeping a trace of the plate's own color. */
    const val NEAR_BLACK = 0xFF1C1C1E.toInt()
    private const val DARK_MIX = 0.92f

    fun alpha(p: Int) = (p ushr 24) and 0xFF
    private fun r(p: Int) = (p shr 16) and 0xFF
    private fun g(p: Int) = (p shr 8) and 0xFF
    private fun b(p: Int) = p and 0xFF
    private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b

    /** Perceived brightness, 0 to 1. */
    fun luminance(p: Int) = (0.2126f * r(p) + 0.7152f * g(p) + 0.0722f * b(p)) / 255f

    /** [from] moved toward [to] by [t], keeping [from]'s alpha. */
    fun mix(from: Int, to: Int, t: Float): Int {
        fun ch(a: Int, b: Int) = (a + (b - a) * t).roundToInt().coerceIn(0, 255)
        return argb(alpha(from), ch(r(from), r(to)), ch(g(from), g(to)), ch(b(from), b(to)))
    }

    /** Dark (S-032): the plate goes near black; the glyph, drawn over it, keeps its colors. */
    fun darkPlate(p: Int) = mix(p, NEAR_BLACK, DARK_MIX)

    /** Tinted's plate: deep in dark, pale in light. */
    fun tintedPlate(tint: Int, dark: Boolean) = if (dark) mix(tint or OPAQUE, 0xFF000000.toInt(), 0.86f) else mix(tint or OPAQUE, -0x1, 0.82f)

    /** Tinted, from a monochrome layer: the tint, as opaque as the mask. */
    fun tintMask(mask: Int, tint: Int) = (alpha(mask) shl 24) or (tint and 0xFFFFFF)

    /**
     * Tinted, from a glyph that has no monochrome layer: the glyph turned gray, times the tint. Lifted a little so
     * its dark parts still read on the dark plate.
     */
    fun tintGlyph(p: Int, tint: Int): Int {
        val k = LIFT + (1 - LIFT) * luminance(p)
        return argb(alpha(p), (r(tint) * k).roundToInt(), (g(tint) * k).roundToInt(), (b(tint) * k).roundToInt())
    }

    /** Clear: a white glyph on glass, as opaque as the glyph is bright, so its shape still reads. */
    fun clearGlyph(p: Int) = argb((alpha(p) * (LIFT + (1 - LIFT) * luminance(p))).roundToInt(), 255, 255, 255)

    /** Clear, from a monochrome layer: white, as opaque as the mask. */
    fun clearMask(mask: Int) = (alpha(mask) shl 24) or 0xFFFFFF

    private const val OPAQUE = 0xFF shl 24
    private const val LIFT = 0.35f
}
