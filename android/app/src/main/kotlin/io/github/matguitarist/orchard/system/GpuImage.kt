package io.github.matguitarist.orchard.system

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/**
 * A picture, done changing, kept by the GPU: uploaded once, here, rather than by a frame, and again after every
 * pause, as a bitmap in ordinary memory is. Nothing may read its pixels after this. When the copy fails (too large,
 * graphics memory full), the bitmap is used as it is. [owned]: this bitmap is ours to free once copied; not one a
 * Drawable may still be holding.
 */
fun Bitmap.onGpu(owned: Boolean = false): ImageBitmap {
    if (config == Bitmap.Config.HARDWARE) return asImageBitmap()
    val hardware = copy(Bitmap.Config.HARDWARE, false) ?: return asImageBitmap()
    if (owned) recycle()
    return hardware.asImageBitmap()
}

/**
 * This drawable drawn once at [width] × [height] (its own size by default, [fallback] when it has none), kept
 * by the GPU. Off the main thread where it can be.
 */
fun Drawable.onGpu(width: Int = intrinsicWidth, height: Int = intrinsicHeight, fallback: Int = 192): ImageBitmap {
    val w = if (width > 0) width else fallback
    val h = if (height > 0) height else fallback
    val bitmap = toBitmap(w, h)
    // A BitmapDrawable at its own size hands back its own bitmap, which it keeps using.
    return bitmap.onGpu(owned = !(this is BitmapDrawable && bitmap === this.bitmap))
}

/** This drawable at its own size, but no larger than [maxSide] pixels either way, kept by the GPU. */
fun Drawable.onGpuWithin(maxSide: Int): ImageBitmap {
    val w = intrinsicWidth
    val h = intrinsicHeight
    if (w <= 0 || h <= 0) return onGpu(maxSide, maxSide)
    val k = minOf(1f, maxSide / maxOf(w, h).toFloat())
    return onGpu((w * k).toInt().coerceAtLeast(1), (h * k).toInt().coerceAtLeast(1))
}
