package io.github.matguitarist.orchard.system

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The frosted copy of the wallpaper the glass samples (S-036): blurred once, at a half to a quarter size, instead of a
 * blur effect on every platter every frame. A layer blur also leaves what lies outside its clip sharp, which the
 * lens reads when it bends the edges.
 */
object GlassBlur {
    private var source: ImageBitmap? = null
    private val blurred = HashMap<Float, Bitmap>()

    /** How much smaller the copy is: the blur hides it, and a light blur needs more pixels. */
    fun downscale(sigmaPx: Float): Int = (sigmaPx / 2f).roundToInt().coerceIn(2, 4)

    /** [wallpaper] blurred with a Gaussian of [sigmaPx] (screen px), at 1/[downscale] size; one per blur, for the current wallpaper. */
    @Synchronized
    fun of(wallpaper: ImageBitmap, sigmaPx: Float): Bitmap {
        if (source !== wallpaper) {
            source = wallpaper
            blurred.clear()
        }
        return blurred.getOrPut(sigmaPx) {
            val src = wallpaper.asAndroidBitmap().let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }
            val scale = downscale(sigmaPx)
            val w = (src.width / scale).coerceAtLeast(1)
            val h = (src.height / scale).coerceAtLeast(1)
            val small = Bitmap.createScaledBitmap(src, w, h, true)
            val pixels = IntArray(w * h)
            small.getPixels(pixels, 0, w, 0, 0, w, h)
            gaussian(pixels, w, h, sigmaPx / scale)
            Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        }
    }

    /** Three box blurs, which together come close to a Gaussian of [sigma] px. Edges repeat their last pixel. */
    fun gaussian(pixels: IntArray, w: Int, h: Int, sigma: Float) {
        if (sigma < 0.5f) return
        val radius = ((sqrt(4f * sigma * sigma + 1f) - 1f) / 2f).roundToInt().coerceAtLeast(1)
        val tmp = IntArray(pixels.size)
        repeat(3) {
            boxPass(pixels, tmp, w, h, radius, horizontal = true)
            boxPass(tmp, pixels, w, h, radius, horizontal = false)
        }
    }

    /** One running-sum box blur of [radius] along rows or columns, per channel, from [src] into [dst]. */
    fun boxPass(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val length = if (horizontal) w else h
        val span = 2 * radius + 1
        for (line in 0 until lines) {
            fun at(i: Int): Int {
                val c = i.coerceIn(0, length - 1)
                return src[if (horizontal) line * w + c else c * w + line]
            }
            var a = 0; var r = 0; var g = 0; var b = 0
            for (i in -radius..radius) {
                val p = at(i)
                a += p ushr 24; r += (p shr 16) and 0xFF; g += (p shr 8) and 0xFF; b += p and 0xFF
            }
            for (i in 0 until length) {
                dst[if (horizontal) line * w + i else i * w + line] =
                    ((a / span) shl 24) or ((r / span) shl 16) or ((g / span) shl 8) or (b / span)
                val out = at(i - radius)
                val inn = at(i + radius + 1)
                a += (inn ushr 24) - (out ushr 24)
                r += ((inn shr 16) and 0xFF) - ((out shr 16) and 0xFF)
                g += ((inn shr 8) and 0xFF) - ((out shr 8) and 0xFF)
                b += (inn and 0xFF) - (out and 0xFF)
            }
        }
    }
}
