package io.github.matguitarist.orchard.ui


import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import io.github.matguitarist.orchard.data.FolderColor
import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import io.github.matguitarist.orchard.ui.theme.Platter
import io.github.matguitarist.orchard.ui.theme.Surface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.orchard.data.FOLDER_PAGE
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/** An app being moved inside the open folder: where the finger is, and the slot it would take. */
private data class PanelDrag(val app: AppKey, val grab: Offset, val finger: Offset, val index: Int)

/**
 * The open folder (S-013): a glass panel with the folder's apps, 3 × 3 to a page, and its name above,
 * zooming out of the folder's icon over the blurred Home Screen. Tapping outside or back closes it.
 * In edit mode, apps jiggle and can be reordered, or dragged out past the panel's edge onto the pages;
 * the name becomes a field (S-014).
 */
@Composable
fun FolderPanel(c: HomeController, look: GlassLook, metrics: HomeMetrics, safeTop: Dp) {
    val open = c.openFolder ?: return
    val folder = c.layout.folders[open.key]
    if (folder == null) {
        // Dissolved under it (an app removed or uninstalled): nothing left to show.
        LaunchedEffect(open) { c.closeFolder() }
        return
    }
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val g = c.geometry
    fun pt(points: Float) = with(density) { (points * metrics.scale).dp.toPx() }
    val panel = Rect(
        Offset((g.width - pt(PANEL_WIDTH)) / 2, with(density) { safeTop.toPx() } + pt(PANEL_TOP_BELOW_SAFE_AREA)),
        Size(pt(PANEL_WIDTH), pt(PANEL_HEIGHT)),
    )
    val title = Rect(Offset(pt(TITLE_LEFT), panel.top - pt(TITLE_ABOVE_PANEL)), Size(pt(TITLE_WIDTH), pt(TITLE_HEIGHT)))
    // One UI's folder colors (S-062): two rows of swatches under the panel.
    val colors = LocalOrchardTheme.current.folderColors
    val swatchRow = with(density) { 48.dp.toPx() }
    val palette = Rect(Offset(panel.left, panel.bottom + pt(PALETTE_GAP)), Size(panel.width, swatchRow * 2))
    val inner = pt(PANEL_INSET)
    val colPitch = with(density) { metrics.columnPitch.toPx() }
    val rowPitch = with(density) { metrics.rowPitch.toPx() }
    val columnInset = (colPitch - g.icon) / 2

    var dragging by remember(open) { mutableStateOf<PanelDrag?>(null) }
    val order = folder.apps.filter { it in c.apps }
    val shownOrder = dragging?.let { d -> (order - d.app).toMutableList().apply { add(d.index.coerceIn(0, size), d.app) } } ?: order
    val pages = shownOrder.chunked(FOLDER_PAGE).ifEmpty { listOf(emptyList()) }
    val pager = rememberPagerState { pages.size }
    val name = folderName(folder)

    BackHandler { c.closeFolder() }

    /** An icon's top-left, in window pixels, for slot [i] of a page. */
    fun slot(i: Int) = Offset(panel.left + inner + (i % 3) * colPitch, panel.top + inner + (i / 3) * rowPitch)
    val ordering by rememberUpdatedState(order)
    val currentPages by rememberUpdatedState(pages)
    fun indexAt(p: Offset): Int {
        val col = ((p.x - panel.left - inner - g.icon / 2) / colPitch).roundToInt().coerceIn(0, 2)
        val row = ((p.y - panel.top - inner - g.icon / 2) / rowPitch).roundToInt().coerceIn(0, 2)
        return (pager.currentPage * FOLDER_PAGE + row * 3 + col).coerceIn(0, (ordering.size - 1).coerceAtLeast(0))
    }

    Box(
        Modifier
            .fillMaxSize()
            .semantics { paneTitle = name }
            .pointerInput(open, panel) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (c.removing != null || c.folderHandedOff) return@awaitEachGesture
                    if (!panel.contains(down.position)) {
                        // Outside the panel (and its name's field): a tap closes the folder.
                        if (c.editing && title.contains(down.position)) return@awaitEachGesture
                        if (colors && palette.contains(down.position)) return@awaitEachGesture
                        waitForUpOrCancellation(PointerEventPass.Initial)?.let { it.consume(); c.closeFolder() }
                        return@awaitEachGesture
                    }
                    if (pager.currentPageOffsetFraction != 0f) return@awaitEachGesture
                    val page = currentPages.getOrNull(pager.currentPage) ?: return@awaitEachGesture
                    val hitIndex = page.indices.firstOrNull { g.iconRect(slot(it)).contains(down.position) } ?: return@awaitEachGesture
                    val app = page[hitIndex]
                    val topLeft = slot(hitIndex)
                    if (!c.editing) {
                        // A tap goes on to the icon and opens the app; holding starts edit mode, as on the pages.
                        val early = withTimeoutOrNull(LONG_PRESS_MS) {
                            while (true) {
                                val ch = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed || (ch.position - down.position).getDistance() > slop) break
                            }
                            true
                        }
                        if (early != null) return@awaitEachGesture
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        c.actions.startEditing()
                    }
                    // Edit mode: moving past slop picks the app up.
                    while (true) {
                        val ch = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                        if (!ch.pressed) { if (!c.editing) ch.consume(); return@awaitEachGesture }
                        if ((ch.position - down.position).getDistance() > slop) break
                    }
                    val grab = down.position - topLeft
                    dragging = PanelDrag(app, grab, down.position, ordering.indexOf(app))
                    while (true) {
                        val ch = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                        ch.consume()
                        if (!ch.pressed) break
                        when {
                            c.folderHandedOff -> c.dragTo(ch.position)
                            !panel.contains(ch.position) -> {
                                dragging = null
                                c.handOffFromFolder(app, grab, ch.position)
                            }
                            else -> dragging = dragging?.copy(finger = ch.position, index = indexAt(ch.position))
                        }
                    }
                    if (c.folderHandedOff) {
                        c.finishHandOff()
                    } else {
                        dragging?.let { c.actions.reorderInFolder(open.key, it.app, it.index) }
                        dragging = null
                    }
                }
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Zooms out of the folder's icon, and back into it; with Remove animations on, fades in place.
                    val p = c.folderZoom.value
                    if (c.reduceMotion) {
                        alpha = p
                        return@graphicsLayer
                    }
                    val from = g.iconRect(open.iconTopLeft)
                    val start = from.width / panel.width
                    val k = start + (1f - start) * p
                    scaleX = k
                    scaleY = k
                    transformOrigin = TransformOrigin(panel.center.x / g.width, panel.center.y / g.height)
                    translationX = (from.center.x - panel.center.x) * (1f - p)
                    translationY = (from.center.y - panel.center.y) * (1f - p)
                    alpha = (p * 1.6f).coerceIn(0f, 1f)
                },
        ) {
            FolderTitle(name, c.editing, look, metrics, title, onRename = { c.actions.renameFolder(open.key, it) })
            if (colors) FolderPalette(folder.color, palette) { c.actions.recolorFolder(open.key, it) }
            Box(
                Modifier
                    .offset { panel.topLeft.round() }
                    .size(with(density) { panel.width.toDp() }, with(density) { panel.height.toDp() }),
            ) {
                Platter(Surface.FolderPanel, look.wallpaper, look.wallpaperX, look.frosted, look.dark, LocalOrchardTheme.current.shapes.folderPanel, metrics.glassBlur, Modifier.matchParentSize(), tint = folderTint(folder))
                HorizontalPager(pager, Modifier.matchParentSize(), userScrollEnabled = dragging == null) { index ->
                    Box(Modifier.fillMaxSize()) {
                        pages.getOrNull(index)?.forEachIndexed { i, appKey ->
                            if (appKey == dragging?.app) return@forEachIndexed
                            val app = c.apps[appKey] ?: return@forEachIndexed
                            key(appKey) {
                                val target = (slot(i) - panel.topLeft - Offset(columnInset, 0f)).round()
                                val position by animateIntOffsetAsState(target, LocalOrchardTheme.current.motion.itemMove.spec(), label = "folder")
                                AppIcon(
                                    app, metrics,
                                    onOpen = if (c.editing) null else c::open,
                                    showLabel = true,
                                    modifier = Modifier.offset { position },
                                    jiggle = c.jiggleOf(appKey),
                                    onRemove = if (c.editing) ({ c.removing = app }) else null,
                                )
                            }
                        }
                    }
                }
                if (pages.size > 1) {
                    Row(
                        Modifier.align(Alignment.BottomCenter).padding(bottom = (PANEL_DOTS_BOTTOM * metrics.scale).dp),
                        horizontalArrangement = Arrangement.spacedBy(metrics.dotGap),
                    ) {
                        repeat(pages.size) { page ->
                            Canvas(Modifier.size(metrics.dotSize)) {
                                drawCircle(Color.White.copy(alpha = if (page == pager.currentPage) 1f else 0.35f))
                            }
                        }
                    }
                }
            }
        }
        dragging?.let { d ->
            c.apps[d.app]?.let { app ->
                AppIcon(
                    app, metrics, onOpen = null, showLabel = false,
                    modifier = Modifier
                        .offset { (d.finger - d.grab - Offset(columnInset, 0f)).round() }
                        .graphicsLayer { scaleX = 1.1f; scaleY = 1.1f },
                )
            }
        }
    }
}

/**
 * The folder's name above the panel: large bold text, and in edit mode a glass capsule field with a clear
 * button (S-014). The name is saved when typing ends (Done, closing the folder); an empty one gives the
 * folder back its category's name.
 */
@Composable
private fun FolderTitle(name: String, editing: Boolean, look: GlassLook, metrics: HomeMetrics, frame: Rect, onRename: (String) -> Unit) {
    val density = LocalDensity.current
    val focus = LocalFocusManager.current
    val style = TextStyle(color = Color.White, fontSize = (TITLE_FONT * metrics.scale).sp, fontWeight = FontWeight.Bold)
    var text by remember(name) { mutableStateOf(name) }
    val latest by rememberUpdatedState(text)
    val saved by rememberUpdatedState(name)
    fun save(f: FocusManager?) {
        f?.clearFocus()
        if (latest != saved) onRename(latest)
    }
    // Leaving edit mode or closing the folder keeps what was typed.
    DisposableEffect(editing) { onDispose { if (latest != saved) onRename(latest) } }
    Box(
        Modifier
            .offset { frame.topLeft.round() }
            .size(with(density) { frame.width.toDp() }, with(density) { frame.height.toDp() }),
        contentAlignment = Alignment.CenterStart,
    ) {
        val start = (TITLE_TEXT_INSET * metrics.scale).dp
        if (!editing) {
            Text(name, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = start, end = start))
        } else {
            Platter(Surface.FolderTitle, look.wallpaper, look.wallpaperX, look.frosted, look.dark, RoundedCornerShape(50), metrics.glassBlur, Modifier.matchParentSize())
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                textStyle = style,
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save(focus) }),
                modifier = Modifier.padding(start = start, end = start + 40.dp).semantics { contentDescription = name },
            )
            val clear = stringResource(R.string.folder_clear_name)
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 4.dp)
                    .size(48.dp)
                    .clickable(remember { MutableInteractionSource() }, indication = null) { text = "" }
                    .semantics { contentDescription = clear },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size((CLEAR_BUTTON * metrics.scale).dp).clip(CircleShape).background(Color.White.copy(alpha = 0.35f))) {
                    val a = size.width * 0.32f
                    val b = size.width - a
                    drawLine(Color.White, Offset(a, a), Offset(b, b), size.width * 0.1f, StrokeCap.Round)
                    drawLine(Color.White, Offset(b, a), Offset(a, b), size.width * 0.1f, StrokeCap.Round)
                }
            }
        }
    }
}

/** One UI's folder colors (S-062): Default, then the seven colors, four to a row, the chosen one ringed. */
@Composable
private fun FolderPalette(chosen: FolderColor?, frame: Rect, onChoose: (FolderColor?) -> Unit) {
    val density = LocalDensity.current
    val options = listOf<FolderColor?>(null) + FolderColor.entries
    Column(
        Modifier
            .offset { frame.topLeft.round() }
            .size(with(density) { frame.width.toDp() }, with(density) { frame.height.toDp() }),
    ) {
        options.chunked(4).forEach { line ->
            Row(Modifier.fillMaxWidth().height(48.dp)) {
                line.forEach { color ->
                    val label = stringResource(color.nameRes)
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(selected = color == chosen, role = Role.RadioButton) { onChoose(color) }
                            .semantics { contentDescription = label },
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(Modifier.size(30.dp)) {
                            val r = size.minDimension / 2
                            if (color == chosen) drawCircle(Color.White, r, style = Stroke(width = 2.5.dp.toPx()))
                            drawCircle(color?.let { Color(it.argb) } ?: Color.White.copy(alpha = 0.85f), r - 5.dp.toPx())
                            if (color == null) drawCircle(Color.Black.copy(alpha = 0.2f), r - 5.dp.toPx(), style = Stroke(width = 1.dp.toPx()))
                        }
                    }
                }
            }
        }
    }
}

private val FolderColor?.nameRes: Int get() = when (this) {
    null -> R.string.folder_color_default
    FolderColor.Red -> R.string.folder_color_red
    FolderColor.Orange -> R.string.folder_color_orange
    FolderColor.Yellow -> R.string.folder_color_yellow
    FolderColor.Green -> R.string.folder_color_green
    FolderColor.Blue -> R.string.folder_color_blue
    FolderColor.Purple -> R.string.folder_color_purple
    FolderColor.Pink -> R.string.folder_color_pink
}

/** Under One UI's swatches, below the panel. */
private const val PALETTE_GAP = 16f

// The folder's measurements on iOS 27, in points (docs/METRICS.md).
private const val PANEL_WIDTH = 333.5f
private const val PANEL_HEIGHT = 376f
/** 289.5 from the top of the screen, less the 62 pt safe area. */
private const val PANEL_TOP_BELOW_SAFE_AREA = 227.5f
private const val PANEL_INSET = 32.5f
private const val PANEL_DOTS_BOTTOM = 14f
private const val TITLE_LEFT = 45.7f
private const val TITLE_WIDTH = 348.7f
private const val TITLE_HEIGHT = 63.3f
/** The name's field starts 79.8 pt above the panel. */
private const val TITLE_ABOVE_PANEL = 79.8f
private const val TITLE_TEXT_INSET = 31.7f
private const val TITLE_FONT = 34f
private const val CLEAR_BUTTON = 22.3f
private const val LONG_PRESS_MS = 450L
