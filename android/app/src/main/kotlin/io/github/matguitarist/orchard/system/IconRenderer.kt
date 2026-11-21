package io.github.matguitarist.orchard.system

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
import io.github.matguitarist.orchard.data.IconPlate
import io.github.matguitarist.orchard.data.AppFilter
import io.github.matguitarist.orchard.data.PackFallback
import io.github.matguitarist.orchard.data.IconShape
import io.github.matguitarist.orchard.data.IconStyle
import io.github.matguitarist.orchard.ui.theme.continuousPath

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
    fun render(icon: Drawable, user: UserHandle, style: IconStyle, size: Int, component: String = "", pack: LoadedPack? = null, chosen: Drawable? = null): Bitmap {
        // The owner's choice for this app (S-031) beats the pack.
        if (chosen != null) return badged(plain(chosen, size), user, size)
        if (pack != null) {
            pack.filter.drawableFor(component)?.let(pack::drawable)?.let { return badged(plain(it, size), user, size) }
            if (style.packFallback == PackFallback.PackFrame) pack.filter.frameFor(component)?.let { return badged(framed(icon, it, pack, size), user, size) }
        }
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        if (icon is AdaptiveIconDrawable) {
            // Each layer is 108 units for a 72-unit icon: a quarter of the size spills out on every side.
            val spill = size / 4
            listOfNotNull(icon.background, icon.foreground).forEach {
                it.setBounds(-spill, -spill, size + spill, size + spill)
                it.draw(canvas)
            }
        } else {
            drawOnPlate(canvas, icon, size)
        }
        // Everything outside the shape goes, with smooth edges.
        val outside = shapePath(style.shape, size.toFloat()).apply { fillType = Path.FillType.INVERSE_WINDING }
        canvas.drawPath(outside, clear)
        return badged(out, user, size)
    }

    /** The work profile's briefcase on [icon], for its apps. */
    private fun badged(icon: Bitmap, user: UserHandle, size: Int): Bitmap {
        if (user == Process.myUserHandle()) return icon
        return context.packageManager.getUserBadgedIcon(BitmapDrawable(context.resources, icon), user).toBitmap(size, size)
    }

    /** A pack's own icon, as it drew it. */
    private fun plain(icon: Drawable, size: Int): Bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
        icon.setBounds(0, 0, size, size)
        icon.draw(Canvas(it))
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
        frame.mask?.let(pack::drawable)?.let { mask ->
            val cut = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
            layerCanvas.drawBitmap(plain(mask, size), 0f, 0f, cut)
        }
        frame.back?.let(pack::drawable)?.let { it.setBounds(0, 0, size, size); it.draw(canvas) }
        canvas.drawBitmap(layer, 0f, 0f, null)
        frame.upon?.let(pack::drawable)?.let { it.setBounds(0, 0, size, size); it.draw(canvas) }
        return out
    }

    /**
     * An old icon (S-029): drawn full-bleed when it fills its square, a hair larger so no edge shows; else shrunk
     * onto a plate of its own edge color, so no white border shows around it.
     */
    private fun drawOnPlate(canvas: Canvas, icon: Drawable, size: Int) {
        val probe = icon.toBitmap(PROBE, PROBE, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(PROBE * PROBE).also { probe.getPixels(it, 0, PROBE, 0, 0, PROBE, PROBE) }
        if (IconPlate.fillsSquare(pixels, PROBE, PROBE)) {
            val bleed = size / 50
            icon.setBounds(-bleed, -bleed, size + bleed, size + bleed)
            icon.draw(canvas)
            return
        }
        canvas.drawColor(IconPlate.color(pixels, PROBE, PROBE))
        val inset = ((1 - IconPlate.SCALE) * size / 2).toInt()
        icon.setBounds(inset, inset, size - inset, size - inset)
        icon.draw(canvas)
    }

    companion object {
        /** The size old icons are read at to find their edge. */
        private const val PROBE = 64

        /** [shape] as a path filling a square of side [size]. */
        fun shapePath(shape: IconShape, size: Float): Path {
            if (shape.continuous) return continuousPath(size, size, size * shape.corners[0]).asAndroidPath()
            val radii = shape.corners.flatMap { listOf(it * size, it * size) }.toFloatArray()
            return Path().apply { addRoundRect(RectF(0f, 0f, size, size), radii, Path.Direction.CW) }
        }
    }
}
