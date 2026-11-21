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
import io.github.matguitarist.orchard.data.IconShape
import io.github.matguitarist.orchard.data.IconStyle
import io.github.matguitarist.orchard.ui.theme.continuousPath

/**
 * Draws an app's icon the way Customize says (M4): its adaptive layers full-bleed in the chosen shape, then the
 * work badge. The result is transparent outside the shape, so anything can draw it as is.
 */
class IconRenderer(private val context: Context) {
    private val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }

    fun render(icon: Drawable, user: UserHandle, style: IconStyle, size: Int): Bitmap {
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
            icon.setBounds(0, 0, size, size)
            icon.draw(canvas)
        }
        // Everything outside the shape goes, with smooth edges.
        val outside = shapePath(style.shape, size.toFloat()).apply { fillType = Path.FillType.INVERSE_WINDING }
        canvas.drawPath(outside, clear)
        if (user == Process.myUserHandle()) return out
        return context.packageManager.getUserBadgedIcon(BitmapDrawable(context.resources, out), user).toBitmap(size, size)
    }

    companion object {
        /** [shape] as a path filling a square of side [size]. */
        fun shapePath(shape: IconShape, size: Float): Path {
            if (shape.continuous) return continuousPath(size, size, size * shape.corners[0]).asAndroidPath()
            val radii = shape.corners.flatMap { listOf(it * size, it * size) }.toFloatArray()
            return Path().apply { addRoundRect(RectF(0f, 0f, size, size), radii, Path.Direction.CW) }
        }
    }
}
