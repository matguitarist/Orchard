package io.github.matguitarist.orchard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/** One row of a glass menu; a row without [onClick] is greyed (the feature isn't built yet). */
class MenuRow(val label: String, val onClick: (() -> Unit)?)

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
fun GlassMenu(rows: List<MenuRow>, look: GlassLook, metrics: HomeMetrics, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(metrics.menuCorner)
    val ink = if (look.dark) Color.White else Color.Black
    Box(modifier.width(metrics.menuWidth)) {
        GlassPlatter(look.wallpaper, look.wallpaperX, look.frosted, look.dark, shape, metrics.glassBlur, Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(if (look.dark) Color.Black.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.55f), shape))
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            rows.forEachIndexed { i, row ->
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = ink.copy(alpha = 0.15f))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = maxOf(metrics.menuRow, 48.dp))
                        .clickable(enabled = row.onClick != null, role = Role.Button) { row.onClick?.invoke() }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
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
