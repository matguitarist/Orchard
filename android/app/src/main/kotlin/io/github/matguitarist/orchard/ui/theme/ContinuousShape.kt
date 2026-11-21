package io.github.matguitarist.orchard.ui.theme

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.min

/**
 * A rounded rectangle with Apple's continuous corners: the curve starts 1.528 × radius from each corner and
 * eases in, so there is no visible joint where the straight edge meets the arc. The control points are
 * those of UIBezierPath's continuous rounded rect.
 */
/** A shape that can say its corner radius, so the glass lens (S-036) bends along the same curve. */
interface HasCornerRadius {
    fun cornerPx(size: Size, density: Density): Float
}

class ContinuousRoundedShape(private val radiusFraction: Float) : Shape, HasCornerRadius {
    override fun cornerPx(size: Size, density: Density): Float = min(size.width, size.height) * radiusFraction

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(continuousPath(size.width, size.height, min(size.width, size.height) * radiusFraction))

    companion object {
        /** iOS app icons. */
        val Icon = ContinuousRoundedShape(HomeMetrics.ICON_CORNER_RATIO)
        /** The dock platter: 30 pt corners on a 117.3 pt height. */
        val Dock = ContinuousRoundedShape(HomeMetrics.DOCK_CORNER / HomeMetrics.DOCK_HEIGHT)
    }
}

/** Continuous corners of one radius at any size: widgets (S-024), whose corners stay the same as they grow. */
class ContinuousCornerShape(private val radius: Dp) : Shape, HasCornerRadius {
    override fun cornerPx(size: Size, density: Density): Float = with(density) { radius.toPx() }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(continuousPath(size.width, size.height, with(density) { radius.toPx() }))
}

/** The continuous rounded rect as a Path, with corner radius [radius], limited so corners never overlap. */
fun continuousPath(w: Float, h: Float, radius: Float): Path {
    val r = min(radius, min(w, h) / 2f / EXTENT)
    val p = Path()
    p.moveTo(EXTENT * r, 0f)
    // Top edge, then the top-right corner.
    p.lineTo(w - EXTENT * r, 0f)
    p.cubicTo(w - 1.08849323f * r, 0f, w - 0.86840689f * r, 0.02221656f * r, w - 0.66993427f * r, 0.06549600f * r)
    p.lineTo(w - 0.63149399f * r, 0.07491100f * r)
    p.cubicTo(w - 0.37282392f * r, 0.16905899f * r, w - 0.16905899f * r, 0.37282392f * r, w - 0.07491100f * r, 0.63149399f * r)
    p.lineTo(w - 0.06549600f * r, 0.66993427f * r)
    p.cubicTo(w - 0.02221656f * r, 0.86840689f * r, w, 1.08849323f * r, w, EXTENT * r)
    // Right edge, then the bottom-right corner.
    p.lineTo(w, h - EXTENT * r)
    p.cubicTo(w, h - 1.08849323f * r, w - 0.02221656f * r, h - 0.86840689f * r, w - 0.06549600f * r, h - 0.66993427f * r)
    p.lineTo(w - 0.07491100f * r, h - 0.63149399f * r)
    p.cubicTo(w - 0.16905899f * r, h - 0.37282392f * r, w - 0.37282392f * r, h - 0.16905899f * r, w - 0.63149399f * r, h - 0.07491100f * r)
    p.lineTo(w - 0.66993427f * r, h - 0.06549600f * r)
    p.cubicTo(w - 0.86840689f * r, h - 0.02221656f * r, w - 1.08849323f * r, h, w - EXTENT * r, h)
    // Bottom edge, then the bottom-left corner.
    p.lineTo(EXTENT * r, h)
    p.cubicTo(1.08849323f * r, h, 0.86840689f * r, h - 0.02221656f * r, 0.66993427f * r, h - 0.06549600f * r)
    p.lineTo(0.63149399f * r, h - 0.07491100f * r)
    p.cubicTo(0.37282392f * r, h - 0.16905899f * r, 0.16905899f * r, h - 0.37282392f * r, 0.07491100f * r, h - 0.63149399f * r)
    p.lineTo(0.06549600f * r, h - 0.66993427f * r)
    p.cubicTo(0.02221656f * r, h - 0.86840689f * r, 0f, h - 1.08849323f * r, 0f, h - EXTENT * r)
    // Left edge, then the top-left corner.
    p.lineTo(0f, EXTENT * r)
    p.cubicTo(0f, 1.08849323f * r, 0.02221656f * r, 0.86840689f * r, 0.06549600f * r, 0.66993427f * r)
    p.lineTo(0.07491100f * r, 0.63149399f * r)
    p.cubicTo(0.16905899f * r, 0.37282392f * r, 0.37282392f * r, 0.16905899f * r, 0.63149399f * r, 0.07491100f * r)
    p.lineTo(0.66993427f * r, 0.06549600f * r)
    p.cubicTo(0.86840689f * r, 0.02221656f * r, 1.08849323f * r, 0f, EXTENT * r, 0f)
    p.close()
    return p
}

/** How far from a corner the continuous curve starts, in radii. */
const val EXTENT = 1.52866483f
