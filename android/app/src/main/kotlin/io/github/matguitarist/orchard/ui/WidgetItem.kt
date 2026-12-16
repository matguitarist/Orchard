package io.github.matguitarist.orchard.ui

import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import io.github.matguitarist.orchard.ui.theme.Platter
import io.github.matguitarist.orchard.ui.theme.Surface
import io.github.matguitarist.androidlib.glass.ContinuousCornerShape
import io.github.matguitarist.androidlib.glass.maskClip

import android.appwidget.AppWidgetHostView
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.unit.dp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.BuiltInWidget
import io.github.matguitarist.orchard.data.WidgetSize
import io.github.matguitarist.orchard.data.WidgetKey
import io.github.matguitarist.orchard.data.Widget
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import io.github.matguitarist.orchard.ui.theme.LocalLargeIcons
import androidx.compose.ui.graphics.asComposeRenderEffect

/**
 * An Android widget on a page (S-021): its live view, clipped to the widget's corners, with its app's name
 * under it, as on iOS. [modifier] places it as a one-cell item would be, so drags and drops line up.
 * [live] false draws it for the drag layer.
 */
@Composable
fun WidgetItem(
    c: HomeController,
    key: WidgetKey,
    look: GlassLook,
    metrics: HomeMetrics,
    live: Boolean,
    modifier: Modifier,
    actions: List<CustomAccessibilityAction> = emptyList(),
    showLabel: Boolean = true,
) {
    // While its handle is held, it shows at the size the finger is at (S-022).
    val widget = c.shown.widgets[key] ?: c.layout.widgets[key] ?: return
    val width = metrics.widgetWidth(widget.size.columns)
    val height = metrics.widgetHeight(widget.size.rows)
    val label = widgetLabel(c, widget.front)
    val stack = if (widget.stack.isEmpty()) null else key(key) { rememberPagerState(initialPage = widget.shown) { widget.members.size } }
    val resizing = c.resizing?.key == key
    val jiggle = if (live && !resizing) c.jiggleOf(key) else null
    val resizeTo = stringResource(R.string.widget_resize, "%s")
    val sizeNames = WidgetSize.entries.associateWith { stringResource(widgetSizeName(it)) }
    val resizeActions = if (c.editing && live) {
        remember(widget.appWidgetId, widget.size, widget.stack.size, metrics.columnPitch, metrics.rowPitch) { c.sizesOf(key) }.filter { it != widget.size }.map { size ->
            CustomAccessibilityAction(resizeTo.replace("%s", sizeNames.getValue(size))) { c.actions.setWidgetSize(key, size) }
        }
    } else emptyList()
    Column(
        modifier
            .offset(x = (metrics.columnPitch - metrics.iconSize) / 2 - metrics.widgetOutset, y = -metrics.widgetOutset)
            .width(width)
            // A widget is large: it rocks a third as far as an icon.
            .graphicsLayer { rotationZ = (jiggle?.invoke() ?: 0f) / 3f },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(width, height)
                .semantics {
                    contentDescription = label
                    customActions = actions + resizeActions
                },
        ) {
            // The frame (S-024): glass in the widget's continuous-corner shape, the widget clipped to it on top.
            // A widget without a background of its own shows the glass; in the Clear look, every widget does.
            val shape = remember(metrics) { ContinuousCornerShape(metrics.widgetCorner) }
            Box(Modifier.fillMaxSize().maskClip(shape)) {
                Platter(Surface.Widget, look.wallpaper, look.wallpaperX, look.frosted, look.dark, shape, metrics.glassBlur, Modifier.matchParentSize(), clip = false)
                @Composable
                fun Member(member: Widget) = WidgetMemberContent(member, widget.size, width.value, height.value, c.editing, look, metrics, c.actions)
                if (stack == null) Member(widget) else WidgetStack(c, key, widget, live, stack) { Member(it) }
            }
            // A stack's dots stand just outside its right edge, as on iOS.
            if (stack != null) {
                StackDots(widget.members.size, stack, c.editing, look.dark, metrics, Modifier.align(Alignment.CenterEnd).offset(x = (11 * metrics.scale).dp))
            }
            // The resize handle (S-022): a white arc hugging the bottom-right corner, in edit mode.
            if (c.editing && live && c.drag == null && stack == null) ResizeHandle(metrics, Modifier.matchParentSize())
            // The "–" (S-023), just inside the top-left corner, with a finger-sized target.
            if (c.editing && live) {
                val inset = metrics.widgetCorner * HomeGeometry.WIDGET_BADGE_INSET
                val removeLabel = stringResource(R.string.remove_badge, label)
                Box(
                    Modifier
                        .offset(inset - HomeGeometry.BADGE_TOUCH / 2, inset - HomeGeometry.BADGE_TOUCH / 2)
                        .size(HomeGeometry.BADGE_TOUCH)
                        .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) { c.removingWidget = key }
                        .semantics { contentDescription = removeLabel },
                    contentAlignment = Alignment.Center,
                ) {
                    RemoveBadge(Modifier.size(metrics.deleteBadge))
                }
            }
        }
        if (showLabel && !LocalLargeIcons.current && label.isNotEmpty()) IconLabel(label, metrics, Modifier.fillMaxWidth().padding(top = metrics.labelGap))
    }
}

/** Shared widget content renderer for both Home Screen pages and the Today View (handles Clear look + resizing). */
@Composable
fun WidgetMemberContent(
    member: Widget,
    size: WidgetSize,
    widthDp: Float,
    heightDp: Float,
    editing: Boolean,
    look: GlassLook,
    metrics: HomeMetrics,
    actions: HomeActions,
) = key(member.appWidgetId, member.builtIn) {
    val builtIn = member.builtIn
    if (builtIn != null) {
        BuiltInWidgetContent(
            builtIn, size, look.dark, look.clear, metrics, actions,
            // A tap opens the widget's app, or asks for calendar access; edit mode keeps taps.
            Modifier.fillMaxSize().then(if (editing) Modifier else Modifier.clickable { actions.openBuiltIn(builtIn) }),
        )
    } else {
        AndroidView(
            factory = { context -> actions.widgetView(context, member.appWidgetId) ?: View(context) },
            modifier = Modifier.fillMaxSize().graphicsLayer { if (look.clear) renderEffect = ClearWidget },
            update = { view -> (view as? AppWidgetHostView)?.let { actions.resizeWidget(it, widthDp, heightDp) } },
        )
    }
}

/** The name under a widget: its app's, or Orchard's own widget's. */
@Composable
fun widgetLabel(c: HomeController, widget: Widget): String {
    widget.builtIn?.let { return stringResource(builtInName(it)) }
    val packageName = widget.provider.substringBefore('/')
    return c.apps.values.firstOrNull { it.component.packageName == packageName && it.key.userSerial == widget.userSerial }?.label.orEmpty()
}

/**
 * A stack of widgets (S-027): one at a time, flipped by a vertical swipe outside edit mode, with a column of dots
 * at its right edge while it moves. The widget it settles on is saved.
 */
@Composable
private fun WidgetStack(c: HomeController, key: WidgetKey, widget: Widget, live: Boolean, pager: PagerState, member: @Composable (Widget) -> Unit) {
    val members = widget.members
    LaunchedEffect(pager.settledPage) {
        if (live && pager.settledPage != widget.shown) c.actions.showInStack(key, pager.settledPage)
    }
    LaunchedEffect(widget.shown) {
        if (pager.settledPage != widget.shown && !pager.isScrollInProgress) pager.scrollToPage(widget.shown)
    }
    VerticalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = live && !c.editing, beyondViewportPageCount = 1) { members.getOrNull(it)?.let { w -> member(w) } }
}

/** A stack's dots, one per widget, the one showing brighter: while it moves and a moment after, and in edit mode. */
@Composable
private fun StackDots(count: Int, pager: PagerState, editing: Boolean, dark: Boolean, metrics: HomeMetrics, modifier: Modifier) {
    var moving by remember { mutableStateOf(false) }
    LaunchedEffect(pager.isScrollInProgress) {
        if (pager.isScrollInProgress) moving = true else { delay(1200); moving = false }
    }
    val alpha by animateFloatAsState(if (moving || editing) 1f else 0f, LocalOrchardTheme.current.motion.stackDots.spec(), label = "stackDots")
    Column(modifier.graphicsLayer { this.alpha = alpha }, verticalArrangement = Arrangement.spacedBy((4 * metrics.scale).dp)) {
        repeat(count) { i ->
            val on = i == pager.currentPage
            // White with a thin dark ring: seen on any wallpaper.
            Box(
                Modifier.size((6 * metrics.scale).dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = if (dark) 0.15f else 0.3f))
                    .padding((0.75f * metrics.scale).dp).clip(CircleShape)
                    .background(Color.White.copy(alpha = if (on) 1f else 0.5f)),
            )
        }
    }
}

@Composable
private fun ResizeHandle(metrics: HomeMetrics, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = (5 * metrics.scale).dp.toPx()
        val r = metrics.widgetCorner.toPx() - stroke / 2
        val arc = Rect(Offset(size.width - stroke / 2 - 2 * r, size.height - stroke / 2 - 2 * r), Size(2 * r, 2 * r))
        // A soft dark edge keeps it visible on a light widget.
        drawArc(Color.Black.copy(alpha = 0.3f), 0f, 90f, useCenter = false, topLeft = arc.topLeft + Offset(0f, stroke * 0.35f), size = arc.size, style = Stroke(stroke * 1.5f, cap = StrokeCap.Round))
        drawArc(Color.White, 0f, 90f, useCenter = false, topLeft = arc.topLeft, size = arc.size, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

/** The Clear look on a widget: its colors drained and two-thirds opaque, so the glass shows through. */
private val ClearWidget = android.graphics.RenderEffect.createColorFilterEffect(
    android.graphics.ColorMatrixColorFilter(
        android.graphics.ColorMatrix().apply {
            setSaturation(0f)
            postConcat(android.graphics.ColorMatrix().apply { setScale(1f, 1f, 1f, CLEAR_ALPHA) })
        },
    ),
).asComposeRenderEffect()

private const val CLEAR_ALPHA = 0.62f

fun builtInName(widget: BuiltInWidget) = when (widget) {
    BuiltInWidget.Clock -> R.string.widget_clock
    BuiltInWidget.Calendar -> R.string.widget_calendar
    BuiltInWidget.Battery -> R.string.widget_battery
    BuiltInWidget.Photos -> R.string.widget_photos
}

fun widgetSizeName(size: WidgetSize) = when (size) {
    WidgetSize.Small -> R.string.widget_size_small
    WidgetSize.Medium -> R.string.widget_size_medium
    WidgetSize.Large -> R.string.widget_size_large
    WidgetSize.ExtraLarge -> R.string.widget_size_xl
}
