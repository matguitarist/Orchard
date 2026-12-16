package io.github.matguitarist.orchard.ui

import io.github.matguitarist.orchard.ui.theme.Platter
import io.github.matguitarist.orchard.ui.theme.Surface
import io.github.matguitarist.androidlib.glass.ContinuousCornerShape
import io.github.matguitarist.androidlib.glass.maskClip

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.LaunchedEffect
import android.appwidget.AppWidgetHostView
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.Today
import io.github.matguitarist.orchard.data.Widget
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/**
 * The Today View (S-050): a column of widgets that slides in from the left over the first page, the pages
 * blurring behind it. Edit, at its foot, shows each widget's "–" and a "+" for the gallery; a long press then
 * drags a widget up or down.
 */
@Composable
fun TodayView(c: HomeController, look: GlassLook, metrics: HomeMetrics, safeTop: Dp) {
    val reveal = c.today
    // Built the first time it opens, then kept while closed (not placed, so not drawn or touched): opening it again
    // doesn't rebuild every widget, which took a frame or two each time.
    // It is built ahead, once the first page rests (where it opens from), so its first open isn't a frame of 10 ms.
    var built by remember { mutableStateOf(false) }
    if (reveal.isOpen) built = true
    LaunchedEffect(Unit) {
        snapshotFlow { c.pager.currentPage == 0 && !c.pager.isScrollInProgress }.first { it }
        delay(PREBUILD_DELAY_MS)
        built = true
    }
    if (!built) return
    val s = metrics.scale
    val widgets = Today.widgets(c.layout)
    BackHandler(enabled = reveal.isOpen) { if (reveal.editing) reveal.editing = false else reveal.close() }
    val dim = if (look.dark) 0.3f else 0.12f
    val drag = rememberDraggableState { reveal.drag(it) }
    val title = stringResource(R.string.today_view)
    Box(
        Modifier
            .fillMaxSize()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) { if (reveal.isOpen) placeable.place(0, 0) }
            }
            .onSizeChanged { reveal.width = it.width.toFloat().coerceAtLeast(1f) }
            // Read while drawing: the slide redraws the dim without recomposing.
            .drawBehind { drawRect(Color.Black.copy(alpha = dim * reveal.share)) }
            // A swipe left sends it back; vertical moves scroll the column.
            .draggable(drag, Orientation.Horizontal, onDragStopped = { reveal.release(it) })
            .semantics { paneTitle = title },
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { translationX = (reveal.share - 1f) * size.width }) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = safeTop + (16 * s).dp, bottom = (40 * s).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (reveal.editing) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = (20 * s).dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        val addLabel = stringResource(R.string.add_widget)
                        GlassCapsuleButton("+", look, metrics, onClick = { c.openWidgetGallery(forToday = true) }, bold = true,
                            modifier = Modifier.semantics { contentDescription = addLabel })
                        GlassCapsuleButton(stringResource(R.string.done), look, metrics, onClick = { reveal.editing = false }, bold = true)
                    }
                    Spacer(Modifier.height((8 * s).dp))
                }
                // Its clocks tick only while it shows.
                CompositionLocalProvider(LocalWidgetsLive provides reveal.isOpen) { TodayColumn(c, widgets, look, metrics) }
                Spacer(Modifier.height((20 * s).dp))
                if (!reveal.editing) GlassCapsuleButton(stringResource(R.string.edit), look, metrics, onClick = { reveal.editing = true })
            }
        }
    }
}

/** The widgets, with adjacent Small widgets paired side-by-side; in edit mode they drag to a new place. */
@Composable
private fun TodayColumn(c: HomeController, widgets: List<Widget>, look: GlassLook, metrics: HomeMetrics) {
    val s = metrics.scale
    val editing = c.today.editing
    var dragging by remember { mutableIntStateOf(-1) }
    var dx by remember { mutableFloatStateOf(0f) }
    var dy by remember { mutableFloatStateOf(0f) }
    var columnCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val bounds = remember { mutableStateMapOf<Int, Rect>() }
    LaunchedEffect(widgets.size) { bounds.keys.retainAll(widgets.indices.toSet()) }
    val moveEarlier = stringResource(R.string.move_earlier)
    val moveLater = stringResource(R.string.move_later)
    val removeLabel = stringResource(R.string.widget_remove)
    val fullWidth = metrics.widgetWidth(4)
    val pairGap = (fullWidth - metrics.widgetWidth(2) * 2).coerceAtLeast((12 * s).dp)
    val rows = remember(widgets) { Today.rows(widgets) }
    Column(
        Modifier.onGloballyPositioned { columnCoords = it },
        verticalArrangement = Arrangement.spacedBy((20 * s).dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        rows.forEach { row ->
            Row(
                Modifier.width(fullWidth),
                horizontalArrangement = Arrangement.spacedBy(pairGap),
                verticalAlignment = Alignment.Top,
            ) {
                row.forEach { (i, widget) ->
                    key(i, widget.appWidgetId, widget.builtIn) {
                        val label = widgetLabel(c, widget)
                        Box(
                            Modifier
                                .zIndex(if (dragging == i) 1f else 0f)
                                .onGloballyPositioned { coords ->
                                    val origin = columnCoords?.let { if (it.isAttached) it.localPositionOf(coords, Offset.Zero) else null } ?: return@onGloballyPositioned
                                    bounds[i] = Rect(origin, Size(coords.size.width.toFloat(), coords.size.height.toFloat()))
                                }
                                .graphicsLayer { if (dragging == i) { translationX = dx; translationY = dy; scaleX = 1.03f; scaleY = 1.03f } }
                                .then(
                                    if (!editing) Modifier else Modifier.pointerInput(i, widgets.size) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { dragging = i; dx = 0f; dy = 0f },
                                            onDrag = { change, amount -> change.consume(); dx += amount.x; dy += amount.y },
                                            onDragEnd = {
                                                val box = bounds[i]
                                                if (box != null && bounds.isNotEmpty()) {
                                                    val drop = Offset(box.center.x + dx, box.center.y + dy)
                                                    val to = bounds.entries.minByOrNull { (_, r) -> (r.center - drop).getDistanceSquared() }?.key ?: i
                                                    if (to != i) c.actions.moveInToday(i, to)
                                                }
                                                dragging = -1; dx = 0f; dy = 0f
                                            },
                                            onDragCancel = { dragging = -1; dx = 0f; dy = 0f },
                                        )
                                    },
                                )
                                .semantics {
                                    contentDescription = label
                                    if (editing) customActions = listOfNotNull(
                                        CustomAccessibilityAction(removeLabel) { c.actions.removeFromToday(i); true },
                                        if (i > 0) CustomAccessibilityAction(moveEarlier) { c.actions.moveInToday(i, i - 1); true } else null,
                                        if (i < widgets.lastIndex) CustomAccessibilityAction(moveLater) { c.actions.moveInToday(i, i + 1); true } else null,
                                    )
                                },
                        ) {
                            TodayWidget(c, widget, look, metrics)
                            if (editing) {
                                RemoveBadge(
                                    Modifier
                                        .offset(x = (-8 * s).dp, y = (-8 * s).dp)
                                        .size((26 * s).dp)
                                        .clickable(role = Role.Button) { c.actions.removeFromToday(i) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One widget in its glass frame, like a page's (S-024), without the name under it. */
@Composable
private fun TodayWidget(c: HomeController, widget: Widget, look: GlassLook, metrics: HomeMetrics) {
    val width = metrics.widgetWidth(widget.size.columns)
    val height = metrics.widgetHeight(widget.size.rows)
    val shape = remember(metrics) { ContinuousCornerShape(metrics.widgetCorner) }
    Box(Modifier.size(width, height).maskClip(shape)) {
        Platter(Surface.Today, look.wallpaper, look.wallpaperX, look.frosted, look.dark, shape, metrics.glassBlur, Modifier.matchParentSize(), clip = false)
        WidgetMemberContent(widget, widget.size, width.value, height.value, c.today.editing, look, metrics, c.actions)
    }
}

/** How long the first page rests before the Today View is built behind it. */
private const val PREBUILD_DELAY_MS = 600L
