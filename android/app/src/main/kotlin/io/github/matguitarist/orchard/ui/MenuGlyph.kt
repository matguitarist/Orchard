package io.github.matguitarist.orchard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Monochrome trailing glyphs for [GlassMenu] rows, drawn in a uniform thin-stroke iOS style. */
enum class MenuGlyph {
    Biometrics,
    BiometricsOff,
    EditIcon,
    EditHomeScreen,
    Remove,
    AddWidget,
    Customize,
    EditPages,
    Settings,
    Unstack,
    SmartRotate,
    AddToHome,
    Hide,
    Show,
    AppInfo,
    EditStack,
}

@Composable
fun MenuGlyphIcon(glyph: MenuGlyph, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = Stroke(width = size.width * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (glyph) {
            MenuGlyph.Biometrics -> drawBiometrics(color, stroke)
            MenuGlyph.BiometricsOff -> {
                drawBiometrics(color, stroke)
                drawLine(color, Offset(size.width * 0.14f, size.height * 0.14f), Offset(size.width * 0.86f, size.height * 0.86f), stroke.width, StrokeCap.Round)
            }
            MenuGlyph.EditIcon -> drawEditIcon(color, stroke)
            MenuGlyph.EditHomeScreen -> drawEditHomeScreen(color, stroke)
            MenuGlyph.Remove -> drawRemove(color, stroke)
            MenuGlyph.AddWidget, MenuGlyph.AddToHome -> drawAddSquare(color, stroke)
            MenuGlyph.Customize -> drawCustomize(color, stroke)
            MenuGlyph.EditPages -> drawEditPages(color, stroke)
            MenuGlyph.Settings -> drawSettings(color, stroke)
            MenuGlyph.Unstack -> drawUnstack(color, stroke)
            MenuGlyph.SmartRotate -> drawSmartRotate(color, stroke)
            MenuGlyph.Hide -> {
                drawEye(color, stroke)
                drawLine(color, Offset(size.width * 0.16f, size.height * 0.16f), Offset(size.width * 0.84f, size.height * 0.84f), stroke.width, StrokeCap.Round)
            }
            MenuGlyph.Show -> drawEye(color, stroke)
            MenuGlyph.AppInfo -> drawAppInfo(color, stroke)
            MenuGlyph.EditStack -> drawEditStack(color, stroke)
        }
    }
}

private fun DrawScope.drawBiometrics(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    // Three concentric fingerprint arches + center ridge.
    drawArc(color, 200f, 140f, false, Offset(w * 0.12f, h * 0.10f), Size(w * 0.76f, h * 0.76f), style = stroke)
    drawArc(color, 185f, 175f, false, Offset(w * 0.24f, h * 0.23f), Size(w * 0.52f, h * 0.58f), style = stroke)
    drawArc(color, 180f, 180f, false, Offset(w * 0.37f, h * 0.36f), Size(w * 0.26f, h * 0.36f), style = stroke)
    drawLine(color, Offset(w * 0.50f, h * 0.52f), Offset(w * 0.50f, h * 0.86f), stroke.width, StrokeCap.Round)
    drawLine(color, Offset(w * 0.37f, h * 0.54f), Offset(w * 0.37f, h * 0.78f), stroke.width, StrokeCap.Round)
    drawLine(color, Offset(w * 0.63f, h * 0.54f), Offset(w * 0.63f, h * 0.74f), stroke.width, StrokeCap.Round)
}

private fun DrawScope.drawEditIcon(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    // Rounded app-icon frame with open top-right corner and a diagonal pencil.
    val frame = Path().apply {
        moveTo(w * 0.56f, h * 0.16f)
        lineTo(w * 0.28f, h * 0.16f)
        quadraticTo(w * 0.14f, h * 0.16f, w * 0.14f, h * 0.30f)
        lineTo(w * 0.14f, h * 0.72f)
        quadraticTo(w * 0.14f, h * 0.86f, w * 0.28f, h * 0.86f)
        lineTo(w * 0.70f, h * 0.86f)
        quadraticTo(w * 0.84f, h * 0.86f, w * 0.84f, h * 0.72f)
        lineTo(w * 0.84f, h * 0.44f)
    }
    drawPath(frame, color, style = stroke)
    drawLine(color, Offset(w * 0.48f, h * 0.52f), Offset(w * 0.84f, h * 0.16f), stroke.width, StrokeCap.Round)
    drawCircle(color, radius = stroke.width * 0.7f, center = Offset(w * 0.46f, h * 0.54f))
}

private fun DrawScope.drawEditHomeScreen(color: Color, stroke: Stroke) {
    val w = size.width
    val box = w * 0.30f
    val r = CornerRadius(w * 0.08f)
    val a = w * 0.14f
    val b = w * 0.56f
    drawRoundRect(color, Offset(a, a), Size(box, box), r, style = stroke)
    drawRoundRect(color, Offset(b, a), Size(box, box), r, style = stroke)
    drawRoundRect(color, Offset(a, b), Size(box, box), r, style = stroke)
    drawRoundRect(color, Offset(b, b), Size(box, box), r, style = stroke)
}

private fun DrawScope.drawRemove(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    drawCircle(color, radius = w * 0.38f, style = stroke)
    drawLine(color, Offset(w * 0.32f, h * 0.50f), Offset(w * 0.68f, h * 0.50f), stroke.width, StrokeCap.Round)
}

private fun DrawScope.drawAddSquare(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    drawRoundRect(color, Offset(w * 0.14f, h * 0.14f), Size(w * 0.72f, h * 0.72f), CornerRadius(w * 0.16f), style = stroke)
    drawLine(color, Offset(w * 0.50f, h * 0.32f), Offset(w * 0.50f, h * 0.68f), stroke.width, StrokeCap.Round)
    drawLine(color, Offset(w * 0.32f, h * 0.50f), Offset(w * 0.68f, h * 0.50f), stroke.width, StrokeCap.Round)
}

private fun DrawScope.drawCustomize(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val rows = listOf(0.26f to 0.34f, 0.50f to 0.66f, 0.74f to 0.42f)
    val knob = w * 0.085f
    for ((yFrac, xFrac) in rows) {
        val y = h * yFrac
        val x = w * xFrac
        drawLine(color, Offset(w * 0.14f, y), Offset(x - knob, y), stroke.width, StrokeCap.Round)
        drawLine(color, Offset(x + knob, y), Offset(w * 0.86f, y), stroke.width, StrokeCap.Round)
        drawCircle(color, radius = knob, center = Offset(x, y), style = stroke)
    }
}

private fun DrawScope.drawEditPages(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    // Front page card + rear peeking page edge.
    drawRoundRect(color, Offset(w * 0.14f, h * 0.22f), Size(w * 0.52f, h * 0.64f), CornerRadius(w * 0.10f), style = stroke)
    val back = Path().apply {
        moveTo(w * 0.36f, h * 0.14f)
        lineTo(w * 0.74f, h * 0.14f)
        quadraticTo(w * 0.84f, h * 0.14f, w * 0.84f, h * 0.24f)
        lineTo(w * 0.84f, h * 0.72f)
    }
    drawPath(back, color, style = stroke)
}

private fun DrawScope.drawSettings(color: Color, stroke: Stroke) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val inner = size.width * 0.16f
    val ring = size.width * 0.31f
    val toothOut = size.width * 0.41f
    drawCircle(color, radius = inner, center = Offset(cx, cy), style = stroke)
    drawCircle(color, radius = ring, center = Offset(cx, cy), style = stroke)
    for (i in 0 until 8) {
        val a = i * (PI / 4.0)
        val x1 = cx + (ring * cos(a)).toFloat()
        val y1 = cy + (ring * sin(a)).toFloat()
        val x2 = cx + (toothOut * cos(a)).toFloat()
        val y2 = cy + (toothOut * sin(a)).toFloat()
        drawLine(color, Offset(x1, y1), Offset(x2, y2), stroke.width * 1.15f, StrokeCap.Round)
    }
}

private fun DrawScope.drawUnstack(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    drawRoundRect(color, Offset(w * 0.14f, h * 0.18f), Size(w * 0.72f, h * 0.44f), CornerRadius(w * 0.11f), style = stroke)
    val lower = Path().apply {
        moveTo(w * 0.22f, h * 0.78f)
        lineTo(w * 0.78f, h * 0.78f)
    }
    drawPath(lower, color, style = stroke)
}

private fun DrawScope.drawSmartRotate(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    drawArc(color, -60f, 290f, false, Offset(w * 0.16f, h * 0.16f), Size(w * 0.68f, h * 0.68f), style = stroke)
    // Arrowhead at top-right of the arc.
    val head = Path().apply {
        moveTo(w * 0.64f, h * 0.14f)
        lineTo(w * 0.78f, h * 0.26f)
        lineTo(w * 0.62f, h * 0.32f)
    }
    drawPath(head, color, style = stroke)
}

private fun DrawScope.drawEye(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val eye = Path().apply {
        moveTo(w * 0.12f, h * 0.50f)
        quadraticTo(w * 0.50f, h * 0.16f, w * 0.88f, h * 0.50f)
        quadraticTo(w * 0.50f, h * 0.84f, w * 0.12f, h * 0.50f)
    }
    drawPath(eye, color, style = stroke)
    drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.50f, h * 0.50f), style = stroke)
}

private fun DrawScope.drawAppInfo(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    drawCircle(color, radius = w * 0.38f, style = stroke)
    drawCircle(color, radius = stroke.width * 0.7f, center = Offset(w * 0.50f, h * 0.33f))
    drawLine(color, Offset(w * 0.50f, h * 0.47f), Offset(w * 0.50f, h * 0.69f), stroke.width, StrokeCap.Round)
}

private fun DrawScope.drawEditStack(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    drawRoundRect(color, Offset(w * 0.16f, h * 0.16f), Size(w * 0.68f, h * 0.36f), CornerRadius(w * 0.10f), style = stroke)
    drawLine(color, Offset(w * 0.22f, h * 0.67f), Offset(w * 0.78f, h * 0.67f), stroke.width, StrokeCap.Round)
    drawLine(color, Offset(w * 0.28f, h * 0.82f), Offset(w * 0.72f, h * 0.82f), stroke.width, StrokeCap.Round)
}
