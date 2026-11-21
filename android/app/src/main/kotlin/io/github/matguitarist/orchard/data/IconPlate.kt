package io.github.matguitarist.orchard.data

/**
 * Old icons, without adaptive layers (S-029), go on a plate in the icon shape. Works on ARGB pixels, row by row,
 * so it is the same on the phone and in tests.
 */
object IconPlate {
    /** True when the icon covers its square up to the corners: it fills the shape itself, no plate. */
    fun fillsSquare(pixels: IntArray, w: Int, h: Int): Boolean {
        val inset = maxOf(1, w / 16)
        return listOf(inset to inset, w - 1 - inset to inset, inset to h - 1 - inset, w - 1 - inset to h - 1 - inset)
            .all { (x, y) -> alpha(pixels[y * w + x]) > 0xF0 }
    }

    /**
     * The plate's color: the average of the icon's outermost opaque pixels, scanning in from each side, so the
     * plate continues the icon's own edge and no border shows where they meet. White when nothing is opaque.
     */
    fun color(pixels: IntArray, w: Int, h: Int): Int {
        var r = 0L; var g = 0L; var b = 0L; var n = 0L
        fun take(p: Int) { r += (p shr 16) and 0xFF; g += (p shr 8) and 0xFF; b += p and 0xFF; n++ }
        fun firstOpaque(range: IntProgression, at: (Int) -> Int) = range.firstOrNull { alpha(pixels[at(it)]) > 0xC0 }?.let { pixels[at(it)] }
        for (y in 0 until h) {
            firstOpaque(0 until w) { y * w + it }?.let(::take)
            firstOpaque(w - 1 downTo 0) { y * w + it }?.let(::take)
        }
        for (x in 0 until w) {
            firstOpaque(0 until h) { it * w + x }?.let(::take)
            firstOpaque(h - 1 downTo 0) { it * w + x }?.let(::take)
        }
        if (n == 0L) return WHITE
        return (0xFF shl 24) or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
    }

    /** How large an old icon draws on its plate: a little inside, so its own shape reads. */
    const val SCALE = 0.84f
    private const val WHITE = -0x1
    private fun alpha(p: Int) = (p ushr 24) and 0xFF
}
