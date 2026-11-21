package io.github.matguitarist.orchard.data

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Tinted's color as hue and saturation (S-033), always at full brightness, and the color matrix that previews a
 * new tint on icons drawn in the old one while a slider moves: the full redraw waits for the finger to lift.
 */
object TintMath {
    /** Hue 0 to 360 and saturation 0 to 1 of [color]. */
    fun hueSat(color: Int): Pair<Float, Float> {
        val r = ((color shr 16) and 0xFF) / 255f
        val g = ((color shr 8) and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        val max = maxOf(r, g, b)
        val d = max - minOf(r, g, b)
        val hue = when {
            d == 0f -> 0f
            max == r -> 60 * (((g - b) / d) % 6)
            max == g -> 60 * ((b - r) / d + 2)
            else -> 60 * ((r - g) / d + 4)
        }.let { if (it < 0) it + 360 else it }
        return hue to if (max == 0f) 0f else d / max
    }

    /** The opaque color of [hue] and [saturation], at full brightness. */
    fun fromHueSat(hue: Float, saturation: Float): Int {
        val h = ((hue % 360) + 360) % 360 / 60
        val s = saturation.coerceIn(0f, 1f)
        val x = 1 - abs(h % 2 - 1)
        val (r, g, b) = when (h.toInt()) {
            0 -> Triple(1f, x, 0f)
            1 -> Triple(x, 1f, 0f)
            2 -> Triple(0f, 1f, x)
            3 -> Triple(0f, x, 1f)
            4 -> Triple(x, 0f, 1f)
            else -> Triple(1f, 0f, x)
        }
        fun ch(c: Float) = ((1 - s + s * c) * 255).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }

    /** [color] at full brightness, as the sliders can make it: a wallpaper's dark color becomes its hue. */
    fun normalized(color: Int) = hueSat(color).let { (h, s) -> fromHueSat(h, s) }

    /**
     * A 4×5 color matrix (Android's layout) that turns icons tinted [from] into icons tinted about [to]: the hue
     * turned by the difference, the saturation scaled.
     */
    fun previewMatrix(from: Int, to: Int): FloatArray {
        val (h0, s0) = hueSat(from)
        val (h1, s1) = hueSat(to)
        val hue = hueRotation(h1 - h0)
        val sat = saturation(if (s0 < 0.01f) 1f else (s1 / s0).coerceIn(0f, 4f))
        return multiply(sat, hue)
    }

    private const val LR = 0.213f
    private const val LG = 0.715f
    private const val LB = 0.072f

    private fun hueRotation(degrees: Float): FloatArray {
        val rad = Math.toRadians(degrees.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        return floatArrayOf(
            LR + c * (1 - LR) - s * LR, LG - c * LG - s * LG, LB - c * LB + s * (1 - LB), 0f, 0f,
            LR - c * LR + s * 0.143f, LG + c * (1 - LG) + s * 0.140f, LB - c * LB - s * 0.283f, 0f, 0f,
            LR - c * LR - s * (1 - LR), LG - c * LG + s * LG, LB + c * (1 - LB) + s * LB, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    private fun saturation(s: Float) = floatArrayOf(
        LR * (1 - s) + s, LG * (1 - s), LB * (1 - s), 0f, 0f,
        LR * (1 - s), LG * (1 - s) + s, LB * (1 - s), 0f, 0f,
        LR * (1 - s), LG * (1 - s), LB * (1 - s) + s, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )

    /** [a] after [b]: the 3×3 color parts multiplied; no offsets are used. */
    private fun multiply(a: FloatArray, b: FloatArray) = FloatArray(20).also { out ->
        for (row in 0 until 4) for (col in 0 until 4) {
            out[row * 5 + col] = (0 until 4).sumOf { (a[row * 5 + it] * b[it * 5 + col]).toDouble() }.toFloat()
        }
    }

    /** [m] applied to an opaque [color], for tests. */
    fun apply(m: FloatArray, color: Int): Int {
        val c = floatArrayOf(((color shr 16) and 0xFF).toFloat(), ((color shr 8) and 0xFF).toFloat(), (color and 0xFF).toFloat())
        fun ch(row: Int) = (m[row * 5] * c[0] + m[row * 5 + 1] * c[1] + m[row * 5 + 2] * c[2]).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(0) shl 16) or (ch(1) shl 8) or ch(2)
    }
}
