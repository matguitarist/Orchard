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

    /**
     * Where an icon pack's tile sits in its square, as [left, top, right, bottom) in pixels, when the icon is a
     * filled tile with a margin around it (a pack's own rounded square); null for a glyph on nothing, or nothing.
     * Orchard scales that tile up to fill the shape, so pack icons are as large as the others.
     */
    fun tile(pixels: IntArray, w: Int, h: Int): IntArray? {
        var left = w; var top = h; var right = -1; var bottom = -1
        for (y in 0 until h) for (x in 0 until w) if (alpha(pixels[y * w + x]) >= TILE_ALPHA) {
            if (x < left) left = x; if (x > right) right = x
            if (y < top) top = y; if (y > bottom) bottom = y
        }
        if (right < 0) return null
        val tw = right - left + 1; val th = bottom - top + 1
        if (tw < w * MIN_TILE || th < h * MIN_TILE || tw > th * 1.1f || th > tw * 1.1f) return null
        // A tile is filled up to its edges: the middle of each side, a little inside, is opaque.
        val ix = maxOf(1, tw / 25); val iy = maxOf(1, th / 25)
        val mx = left + tw / 2; val my = top + th / 2
        val sides = listOf(left + ix to my, right - ix to my, mx to top + iy, mx to bottom - iy, mx to my)
        if (!sides.all { (x, y) -> alpha(pixels[y * w + x]) >= TILE_ALPHA }) return null
        return intArrayOf(left, top, right + 1, bottom + 1)
    }

    /** How large an old icon draws on its plate: a little inside, so its own shape reads. */
    const val SCALE = 0.84f
    private const val WHITE = -0x1
    /** Opaque enough to count as the tile, past a pack's soft shadow or edge. */
    private const val TILE_ALPHA = 0xC8
    /** A tile covers at least this share of its square's side; smaller, it is a glyph meant to sit small. */
    private const val MIN_TILE = 0.6f
    private fun alpha(p: Int) = (p ushr 24) and 0xFF
}
