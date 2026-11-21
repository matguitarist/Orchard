package io.github.matguitarist.orchard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/** One row of a glass menu; a row without [onClick] is greyed (the feature isn't built yet). [checked] shows a check. */
class MenuRow(val label: String, val checked: Boolean = false, val onClick: (() -> Unit)?)

/** Glass that the pages, menus and buttons share. */
class GlassLook(val wallpaper: ImageBitmap?, val wallpaperX: () -> Float, val frosted: Boolean, val dark: Boolean)

/** A full-screen layer that closes a menu when tapped outside it. */
@Composable
fun Scrim(onDismiss: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.12f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
    )
}

/** An iOS-style menu: glass, a denser tint for legible text, rows 44 pt high with hairlines between them. */
@Composable
fun GlassMenu(rows: List<MenuRow>, look: GlassLook, metrics: HomeMetrics, modifier: Modifier = Modifier, title: String? = null) {
    val shape = RoundedCornerShape(metrics.menuCorner)
    val ink = if (look.dark) Color.White else Color.Black
    Box(modifier.width(metrics.menuWidth)) {
        GlassPlatter(look.wallpaper, look.wallpaperX, look.frosted, look.dark, shape, metrics.glassBlur, Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(if (look.dark) Color.Black.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.55f), shape))
        // A menu with checks leaves room for them on the left, as on iOS.
        val checks = rows.any { it.checked }
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            if (title != null) {
                Text(
                    title,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
                    style = TextStyle(color = ink.copy(alpha = 0.55f), fontSize = (13f * metrics.scale).sp),
                )
            }
            rows.forEachIndexed { i, row ->
                if (i > 0 || title != null) HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = ink.copy(alpha = 0.15f))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = maxOf(metrics.menuRow, 48.dp))
                        .clickable(enabled = row.onClick != null, role = Role.Button) { row.onClick?.invoke() }
                        .semantics { selected = row.checked }
                        .padding(start = if (checks) 40.dp else 16.dp, end = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (row.checked) CheckMark(ink, Modifier.offset(x = (-26).dp).size(14.dp))
                    Text(
                        row.label,
                        style = TextStyle(
                            color = ink.copy(alpha = if (row.onClick != null) 1f else 0.35f),
                            // iOS menus use 17 pt text and follow the text size setting.
                            fontSize = (17f * metrics.scale).sp,
                            fontWeight = FontWeight.Normal,
                        ),
                    )
                }
            }
        }
    }
}

/** The check of a menu's chosen row. */
@Composable
private fun CheckMark(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val path = Path().apply {
            moveTo(size.width * 0.08f, size.height * 0.55f)
            lineTo(size.width * 0.38f, size.height * 0.85f)
            lineTo(size.width * 0.92f, size.height * 0.15f)
        }
        drawPath(path, color, style = Stroke(width = size.width * 0.16f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** A glass capsule button for edit mode's top bar: 68 × 28 pt, in a 48 dp touch target. */
@Composable
fun GlassCapsuleButton(label: String, look: GlassLook, metrics: HomeMetrics, onClick: () -> Unit, modifier: Modifier = Modifier, bold: Boolean = false) {
    val fontScale = LocalDensity.current.fontScale
    Box(
        modifier
            .widthIn(min = metrics.topButtonWidth)
            .height(48.dp)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.widthIn(min = metrics.topButtonWidth).height(metrics.topButtonHeight), contentAlignment = Alignment.Center) {
            GlassPlatter(look.wallpaper, look.wallpaperX, look.frosted, look.dark, RoundedCornerShape(50), metrics.glassBlur, Modifier.matchParentSize())
            Text(
                label,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 12.dp),
                style = TextStyle(
                    color = Color.White,
                    fontSize = (metrics.labelFont.value * 1.1f / fontScale).sp,
                    fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
                ),
            )
        }
    }
}
