package io.github.matguitarist.orchard.system

import io.github.matguitarist.androidlib.glass.continuousPath

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import android.os.UserHandle
import androidx.compose.ui.graphics.asAndroidPath
import androidx.core.graphics.drawable.toBitmap
import kotlin.math.roundToInt
import io.github.matguitarist.orchard.data.IconPlate
import io.github.matguitarist.orchard.data.IconColors
import io.github.matguitarist.orchard.data.IconLook
import io.github.matguitarist.orchard.data.AppFilter
import io.github.matguitarist.orchard.data.PackFallback
import io.github.matguitarist.orchard.data.IconShape
import io.github.matguitarist.orchard.data.IconStyle

/**
 * Draws an app's icon the way Customize says (M4): its adaptive layers full-bleed in the chosen shape, then the
 * work badge. The result is transparent outside the shape, so anything can draw it as is.
 */
class IconRenderer(private val context: Context) {
    private val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }

    /**
     * [component] is "pkg/cls", how an icon pack names the app. With a [pack], its drawable wins; an app it
     * doesn't cover gets its frame, or keeps its own icon on the shape (S-030).
     */
    fun render(
        icon: Drawable, user: UserHandle, style: IconStyle, size: Int, component: String = "", pack: LoadedPack? = null, chosen: Drawable? = null,
        /** The phone's dark theme, for the Auto appearance (S-032). */
        systemDark: Boolean = false,
    ): Bitmap {
        // The owner's choice for this app (S-031) beats the pack.
        if (chosen != null) return badged(fitted(chosen, style, size), user, size)
        if (pack != null) {
            pack.filter.drawableFor(component)?.let(pack::drawable)?.let { return badged(fitted(it, style, size), user, size) }
            if (style.packFallback == PackFallback.PackFrame) pack.filter.frameFor(component)?.let { return badged(framed(icon, it, pack, size), user, size) }
        }
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val dark = style.darkIcons(systemDark)
        if (icon is AdaptiveIconDrawable) drawAdaptive(canvas, icon, style, dark, size) else drawOnPlate(canvas, icon, size, style, dark)
        // Everything outside the shape goes, with smooth edges.
        val outside = shapePath(style.shape, size.toFloat()).apply { fillType = Path.FillType.INVERSE_WINDING }
        canvas.drawPath(outside, clear)
        return badged(out, user, size)
    }

    /** The work profile's briefcase on [icon], for its apps. */
    private fun badged(icon: Bitmap, user: UserHandle, size: Int): Bitmap {
        if (user == Process.myUserHandle()) return icon
        return context.packageManager.getUserBadgedIcon(BitmapDrawable(context.resources, icon), user).toBitmap(size, size)
            .also { if (it !== icon) icon.recycle() }
    }

    /** A pack's own icon, as it drew it. */
    private fun plain(icon: Drawable, size: Int): Bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
        icon.setBounds(0, 0, size, size)
        icon.draw(Canvas(it))
    }

    /**
     * A pack's icon. Most are a rounded tile with a margin: the tile is scaled to fill the square, a hair past it
     * as old icons are, on a plate of its edge color that fills the corners its rounder shape leaves, and cut to
     * the chosen shape, so it has the same outline as the apps' own icons and the folders. Anything else (a
     * glyph on nothing) is drawn as the pack made it.
     */
    private fun fitted(icon: Drawable, style: IconStyle, size: Int): Bitmap {
        val drawn = plain(icon, size)
        val pixels = IntArray(size * size).also { drawn.getPixels(it, 0, size, 0, 0, size, size) }
        val (l, t, r, b) = IconPlate.tile(pixels, size, size)?.toList() ?: return drawn
        val bleed = size / 50f
        val k = (size + 2 * bleed) / maxOf(r - l, b - t)
        val cx = (l + r) / 2f; val cy = (t + b) / 2f
        val left = size / 2f - cx * k; val top = size / 2f - cy * k
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(IconPlate.color(pixels, size, size))
        icon.setBounds(left.roundToInt(), top.roundToInt(), (left + size * k).roundToInt(), (top + size * k).roundToInt())
        icon.draw(canvas)
        canvas.drawPath(shapePath(style.shape, size.toFloat()).apply { fillType = Path.FillType.INVERSE_WINDING }, clear)
        drawn.recycle()
        return out
    }

    /** An app the pack doesn't cover, in the pack's frame: its back, the icon scaled and cut by its mask, its upon. */
    private fun framed(icon: Drawable, frame: AppFilter.Frame, pack: LoadedPack, size: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        // The app's icon, square and full-bleed, scaled into the frame.
        val inner = (size * frame.scale).toInt().coerceAtLeast(1)
        val app = Bitmap.createBitmap(inner, inner, Bitmap.Config.ARGB_8888)
        val appCanvas = Canvas(app)
        if (icon is AdaptiveIconDrawable) {
            val spill = inner / 4
            listOfNotNull(icon.background, icon.foreground).forEach { it.setBounds(-spill, -spill, inner + spill, inner + spill); it.draw(appCanvas) }
        } else {
            icon.setBounds(0, 0, inner, inner); icon.draw(appCanvas)
        }
        val offset = ((size - inner) / 2).toFloat()
        val layer = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val layerCanvas = Canvas(layer)
        layerCanvas.drawBitmap(app, offset, offset, null)
        app.recycle()
        frame.mask?.let(pack::drawable)?.let { mask ->
            val cut = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
            plain(mask, size).let { layerCanvas.drawBitmap(it, 0f, 0f, cut); it.recycle() }
        }
        frame.back?.let(pack::drawable)?.let { it.setBounds(0, 0, size, size); it.draw(canvas) }
        canvas.drawBitmap(layer, 0f, 0f, null)
        layer.recycle()
        frame.upon?.let(pack::drawable)?.let { it.setBounds(0, 0, size, size); it.draw(canvas) }
        return out
    }

    /**
     * An old icon (S-029): drawn full-bleed when it fills its square, a hair larger so no edge shows; else shrunk
     * onto a plate of its own edge color, so no white border shows around it.
     */
    private fun drawOnPlate(canvas: Canvas, icon: Drawable, size: Int, style: IconStyle, dark: Boolean) {
        val probe = icon.toBitmap(PROBE, PROBE, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(PROBE * PROBE).also { probe.getPixels(it, 0, PROBE, 0, 0, PROBE, PROBE) }
        probe.recycle()
        val full = IconPlate.fillsSquare(pixels, PROBE, PROBE)
        val inset = if (full) -size / 50 else ((1 - IconPlate.SCALE) * size / 2).toInt()
        val glyph = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
            icon.setBounds(inset, inset, size - inset, size - inset)
            icon.draw(Canvas(it))
        }
        when (style.look) {
            IconLook.Default, IconLook.Dark -> {
                if (!full) canvas.drawColor(IconPlate.color(pixels, PROBE, PROBE).let { if (dark) IconColors.darkPlate(it) else it })
                canvas.drawBitmap(glyph, 0f, 0f, null)
            }
            IconLook.Tinted -> {
                canvas.drawColor(IconColors.tintedPlate(style.tint, dark))
                canvas.drawBitmap(glyph.mapPixels { IconColors.tintGlyph(it, style.tint) }, 0f, 0f, null)
            }
            IconLook.Clear -> canvas.drawBitmap(glyph.mapPixels(IconColors::clearGlyph), 0f, 0f, null)
        }
        glyph.recycle()
    }

    /**
     * An adaptive icon in its look (S-032). Each layer is 108 units for a 72-unit icon: a quarter of the size
     * spills out on every side. Tinted and Clear use the monochrome layer when the app has one, else its
     * foreground turned gray; Clear leaves the plate empty, for the glass Compose draws behind it.
     */
    private fun drawAdaptive(canvas: Canvas, icon: AdaptiveIconDrawable, style: IconStyle, dark: Boolean, size: Int) {
        val spill = size / 4
        fun layer(d: Drawable) = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
            d.setBounds(-spill, -spill, size + spill, size + spill)
            d.draw(Canvas(it))
        }
        // Each layer is drawn, then freed at once: a phone's worth of icons otherwise fills native memory with them.
        fun Canvas.drawOnce(b: Bitmap) { drawBitmap(b, 0f, 0f, null); b.recycle() }
        val mono = icon.monochrome
        when (style.look) {
            IconLook.Default, IconLook.Dark -> {
                icon.background?.let { bg -> canvas.drawOnce(if (dark) layer(bg).mapPixels(IconColors::darkPlate) else layer(bg)) }
                icon.foreground?.let { canvas.drawOnce(layer(it)) }
            }
            IconLook.Tinted -> {
                canvas.drawColor(IconColors.tintedPlate(style.tint, dark))
                val glyph = mono?.let { layer(it).mapPixels { p -> IconColors.tintMask(p, style.tint) } }
                    ?: icon.foreground?.let { layer(it).mapPixels { p -> IconColors.tintGlyph(p, style.tint) } }
                glyph?.let { canvas.drawOnce(it) }
            }
            IconLook.Clear -> {
                val glyph = mono?.let { layer(it).mapPixels(IconColors::clearMask) } ?: icon.foreground?.let { layer(it).mapPixels(IconColors::clearGlyph) }
                glyph?.let { canvas.drawOnce(it) }
            }
        }
    }

    /** Every pixel of this bitmap through [f], in place. */
    private inline fun Bitmap.mapPixels(f: (Int) -> Int): Bitmap {
        val px = IntArray(width * height)
        getPixels(px, 0, width, 0, 0, width, height)
        for (i in px.indices) px[i] = f(px[i])
        setPixels(px, 0, width, 0, 0, width, height)
        return this
    }

    companion object {
        /** The size old icons are read at to find their edge. */
        private const val PROBE = 64
        private val pathCache = HashMap<Pair<IconShape, Int>, Path>()

        /** [shape] as a path filling a square of side [size]. Cached per (shape, px) to avoid rebuilding 150+ times on reload. */
        fun shapePath(shape: IconShape, size: Float): Path {
            val key = shape to size.toInt()
            val cached = synchronized(pathCache) {
                pathCache.getOrPut(key) {
                    if (shape.continuous) continuousPath(size, size, size * shape.corners[0]).asAndroidPath()
                    else Path().apply {
                        val radii = shape.corners.flatMap { listOf(it * size, it * size) }.toFloatArray()
                        addRoundRect(RectF(0f, 0f, size, size), radii, Path.Direction.CW)
                    }
                }
            }
            return Path(cached)
        }
    }
}
