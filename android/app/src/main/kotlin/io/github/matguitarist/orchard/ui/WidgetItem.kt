package io.github.matguitarist.orchard.ui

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
import io.github.matguitarist.orchard.ui.theme.ContinuousCornerShape
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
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
) {
    // While its handle is held, it shows at the size the finger is at (S-022).
    val widget = c.shown.widgets[key] ?: c.layout.widgets[key] ?: return
    val width = metrics.widgetWidth(widget.size.columns)
    val height = metrics.widgetHeight(widget.size.rows)
    val packageName = widget.provider.substringBefore('/')
    val builtIn = widget.builtIn
    val label = if (builtIn != null) stringResource(builtInName(builtIn))
    else c.apps.values.firstOrNull { it.component.packageName == packageName && it.key.userSerial == widget.userSerial }?.label.orEmpty()
    val resizing = c.resizing?.key == key
    val jiggle = if (live && !resizing) c.jiggleOf(key) else null
    val resizeTo = stringResource(R.string.widget_resize, "%s")
    val sizeNames = WidgetSize.entries.associateWith { stringResource(widgetSizeName(it)) }
    val resizeActions = if (c.editing && live) {
        remember(widget.appWidgetId, widget.size, c.layout) { c.sizesOf(key) }.filter { it != widget.size }.map { size ->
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
            Box(Modifier.fillMaxSize().clip(shape)) {
                GlassPlatter(look.wallpaper, look.wallpaperX, look.frosted, look.dark, shape, metrics.glassBlur, Modifier.matchParentSize())
                if (builtIn != null) {
                    BuiltInWidgetContent(
                        builtIn, widget.size, look.dark, look.clear, metrics, c.actions,
                        // A tap opens the widget's app, or asks for calendar access; edit mode keeps taps.
                        Modifier.fillMaxSize().then(if (c.editing) Modifier else Modifier.clickable { c.actions.openBuiltIn(builtIn) }),
                    )
                } else {
                    AndroidView(
                        factory = { context -> c.actions.widgetView(context, widget.appWidgetId) ?: View(context) },
                        modifier = Modifier.fillMaxSize().graphicsLayer { if (look.clear) renderEffect = ClearWidget },
                        update = { view -> (view as? AppWidgetHostView)?.let { c.actions.resizeWidget(it, width.value, height.value) } },
                    )
                }
            }
            // The resize handle (S-022): a white arc hugging the bottom-right corner, in edit mode.
            if (c.editing && live && c.drag == null) ResizeHandle(metrics, Modifier.matchParentSize())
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
        if (label.isNotEmpty()) IconLabel(label, metrics, Modifier.fillMaxWidth().padding(top = metrics.labelGap))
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
}

fun widgetSizeName(size: WidgetSize) = when (size) {
    WidgetSize.Small -> R.string.widget_size_small
    WidgetSize.Medium -> R.string.widget_size_medium
    WidgetSize.Large -> R.string.widget_size_large
    WidgetSize.ExtraLarge -> R.string.widget_size_xl
}
