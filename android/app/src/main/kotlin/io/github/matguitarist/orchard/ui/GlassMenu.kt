package io.github.matguitarist.orchard.ui


import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import io.github.matguitarist.orchard.ui.theme.MenuLayout
import io.github.matguitarist.orchard.ui.theme.Platter
import io.github.matguitarist.orchard.ui.theme.Surface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/** One row of a glass menu; a row without [onClick] is greyed (the feature isn't built yet). [checked] shows a check. */
class MenuRow(
    val label: String,
    val checked: Boolean = false,
    val icon: ImageBitmap? = null,
    val glyph: MenuGlyph? = null,
    val destructive: Boolean = false,
    val onClick: (() -> Unit)?,
)

/** Glass that the pages, menus and buttons share. */
class GlassLook(
    val wallpaper: ImageBitmap?,
    val wallpaperX: () -> Float,
    val frosted: Boolean,
    val dark: Boolean,
    /** The Clear look (S-032): widgets turn see-through over their glass (S-024). */
    val clear: Boolean = false,
)

/** The glass Clear icons sit on (S-032), or null in the other looks. */
val LocalIconGlass = androidx.compose.runtime.staticCompositionLocalOf<GlassLook?> { null }

/** A full-screen layer that closes a menu when tapped outside it. */
@Composable
fun Scrim(onDismiss: () -> Unit) {
    val dismiss by rememberUpdatedState(onDismiss)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.12f))
            .pointerInput(Unit) { detectTapGestures { dismiss() } },
    )
}

/** An iOS-style menu: glass, a denser tint for legible text, rows 44 pt high with hairlines between them. */
@Composable
fun GlassMenu(rows: List<MenuRow>, look: GlassLook, metrics: HomeMetrics, modifier: Modifier = Modifier, title: String? = null) {
    val shape = RoundedCornerShape(metrics.menuCorner)
    val ink = if (look.dark) Color.White else Color.Black
    Box(modifier.width(metrics.menuWidth)) {
        Platter(Surface.Menu, look.wallpaper, look.wallpaperX, look.frosted, look.dark, shape, metrics.glassBlur, Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(if (look.dark) Color.Black.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.55f), shape))
        // A menu with checks leaves room for them on the left, as on iOS.
        val checks = rows.any { it.checked }
        // One UI lists shortcuts, then the app's own actions as a row of icons (S-062).
        val iconRow = LocalOrchardTheme.current.menuLayout == MenuLayout.ShortcutsThenIcons
        val actions = if (iconRow) rows.filter { it.glyph != null } else emptyList()
        val listed = if (iconRow) rows.filter { it.glyph == null } else rows
        // Material's menu (Pixel): icons at the start of each row, no lines between rows, 15 sp text.
        val material = LocalOrchardTheme.current.menuLayout == MenuLayout.IconsFirst
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            if (title != null) {
                Text(
                    title,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
                    style = TextStyle(color = ink.copy(alpha = 0.55f), fontSize = (13f * metrics.scale).sp),
                )
            }
            listed.forEachIndexed { i, row ->
                if ((i > 0 || title != null) && !material) HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = ink.copy(alpha = 0.15f))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = maxOf(metrics.menuRow, 48.dp))
                        .clickable(enabled = row.onClick != null, role = Role.Button) { row.onClick?.invoke() }
                        .semantics { selected = row.checked }
                        .padding(start = if (checks || material) 40.dp else 16.dp, end = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    val rowColor = if (row.destructive) MenuDestructiveRed else ink
                    val rowAlpha = if (row.onClick != null) 1f else 0.35f
                    if (row.checked) CheckMark(rowColor, Modifier.offset(x = (-26).dp).size(14.dp))
                    if (material) {
                        // Material puts the icon first, in the start padding.
                        val at = Modifier.align(Alignment.CenterStart).offset(x = (-28).dp)
                        if (row.icon != null) {
                            Image(row.icon, contentDescription = null, modifier = at.size(20.dp).clip(LocalOrchardTheme.current.shapes.icon), colorFilter = io.github.matguitarist.orchard.ui.theme.LocalIconFilter.current)
                        } else if (row.glyph != null) {
                            MenuGlyphIcon(row.glyph, rowColor.copy(alpha = rowAlpha * 0.9f), at.size(18.dp))
                        }
                    } else if (row.icon != null) {
                        // A shortcut's icon sits at the end of its row, as on iOS (S-018).
                        Image(row.icon, contentDescription = null, modifier = Modifier.align(Alignment.CenterEnd).size(24.dp).clip(LocalOrchardTheme.current.shapes.icon), colorFilter = io.github.matguitarist.orchard.ui.theme.LocalIconFilter.current)
                    } else if (row.glyph != null) {
                        MenuGlyphIcon(row.glyph, rowColor.copy(alpha = rowAlpha * 0.9f), Modifier.align(Alignment.CenterEnd).size(20.dp))
                    }
                    Text(
                        row.label,
                        modifier = Modifier.padding(end = if (!material && (row.icon != null || row.glyph != null)) 36.dp else 0.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            color = rowColor.copy(alpha = rowAlpha),
                            // iOS menus use 17 pt text and follow the text size setting.
                            fontSize = ((if (material) 15f else 17f) * metrics.scale).sp,
                            fontWeight = FontWeight.Normal,
                        ),
                    )
                }
            }
            if (actions.isNotEmpty()) {
                if (listed.isNotEmpty() || title != null) HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = ink.copy(alpha = 0.15f))
                actions.chunked(MENU_ICONS_PER_ROW).forEach { line ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
                        line.forEach { row -> MenuIconButton(row, ink, metrics, Modifier.weight(1f)) }
                        repeat(MENU_ICONS_PER_ROW - line.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** One of One UI's action icons under a menu: the glyph, its name under it, and a 48 dp target at least. */
@Composable
private fun MenuIconButton(row: MenuRow, ink: Color, metrics: HomeMetrics, modifier: Modifier) {
    val color = (if (row.destructive) MenuDestructiveRed else ink).copy(alpha = if (row.onClick != null) 1f else 0.35f)
    Column(
        modifier
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = row.onClick != null, role = Role.Button) { row.onClick?.invoke() }
            .padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        row.glyph?.let { MenuGlyphIcon(it, color, Modifier.size(22.dp)) }
        Spacer(Modifier.height(6.dp))
        Text(
            row.label,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            style = TextStyle(color = color, fontSize = (12f * metrics.scale).sp, lineHeight = (14f * metrics.scale).sp, hyphens = androidx.compose.ui.text.style.Hyphens.Auto),
        )
    }
}

// Three across leave a long name (Customize, Personnaliser) room to break between syllables, not letters.
private const val MENU_ICONS_PER_ROW = 3

/**
 * Places [menu] at [anchor]'s left (in window pixels), under it when it fits above [bottom], else over it when
 * it fits under [top], else as low as it goes. Fills the screen, so it goes in a full-size box.
 */
@Composable
fun AnchoredMenu(anchor: androidx.compose.ui.geometry.Rect, top: Float, bottom: Float, menu: @Composable () -> Unit) {
    val density = LocalDensity.current
    val gap = with(density) { 12.dp.toPx() }
    val margin = with(density) { 16.dp.toPx() }
    Layout(content = menu, modifier = Modifier.fillMaxSize()) { measurables, constraints ->
        val placeable = measurables.first().measure(Constraints())
        layout(constraints.maxWidth, constraints.maxHeight) {
            val x = anchor.left.coerceIn(margin, maxOf(margin, constraints.maxWidth - placeable.width - margin))
            val below = anchor.bottom + gap
            val above = anchor.top - gap - placeable.height
            val y = when {
                below + placeable.height <= bottom -> below
                above >= top -> above
                else -> (bottom - placeable.height).coerceAtLeast(top)
            }
            placeable.place(x.toInt(), y.toInt())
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

/** A glass capsule button, 68 pt wide at least and [height] high (28 pt unless asked), in a 48 dp touch target. */
@Composable
fun GlassCapsuleButton(
    label: String,
    look: GlassLook,
    metrics: HomeMetrics,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
    height: Dp = metrics.topButtonHeight,
) {
    val fontScale = LocalDensity.current.fontScale
    Box(
        modifier
            .widthIn(min = metrics.topButtonWidth)
            .height(48.dp)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.widthIn(min = metrics.topButtonWidth).height(height), contentAlignment = Alignment.Center) {
            Platter(Surface.MenuButton, look.wallpaper, look.wallpaperX, look.frosted, look.dark, RoundedCornerShape(50), metrics.glassBlur, Modifier.matchParentSize())
            // White on glass; on an opaque light panel (Pixel, Nothing), dark.
            val opaque = LocalOrchardTheme.current.material(Surface.MenuButton).let { it == io.github.matguitarist.orchard.ui.theme.Material.Tonal || it == io.github.matguitarist.orchard.ui.theme.Material.Solid }
            Text(
                label,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 12.dp),
                style = TextStyle(
                    color = if (opaque && !look.dark) Color(0xFF1C1B1F) else Color.White,
                    fontSize = (metrics.labelFont.value * 1.1f / fontScale).sp,
                    fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
                ),
            )
        }
    }
}

private val MenuDestructiveRed = Color(0xFFFF453A)
