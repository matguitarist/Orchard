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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import io.github.matguitarist.orchard.data.WidgetKey
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/**
 * An Android widget on a page (S-021): its live view, clipped to the widget's corners, with its app's name
 * under it, as on iOS. [modifier] places it as a one-cell item would be, so drags and drops line up.
 * [live] false draws it for the drag layer.
 */
@Composable
fun WidgetItem(c: HomeController, key: WidgetKey, metrics: HomeMetrics, live: Boolean, modifier: Modifier) {
    val widget = c.layout.widgets[key] ?: c.shown.widgets[key] ?: return
    val width = metrics.widgetWidth(widget.size.columns)
    val height = metrics.widgetHeight(widget.size.rows)
    val packageName = widget.provider.substringBefore('/')
    val label = c.apps.values.firstOrNull { it.component.packageName == packageName && it.key.userSerial == widget.userSerial }?.label.orEmpty()
    val jiggle = if (live) c.jiggleOf(key) else null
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
                .clip(RoundedCornerShape(metrics.widgetCorner))
                .semantics { contentDescription = label },
        ) {
            AndroidView(
                factory = { context -> c.actions.widgetView(context, widget.appWidgetId) ?: View(context) },
                modifier = Modifier.fillMaxSize(),
                update = { view -> (view as? AppWidgetHostView)?.let { c.actions.resizeWidget(it, width.value, height.value) } },
            )
        }
        if (label.isNotEmpty()) IconLabel(label, metrics, Modifier.fillMaxWidth().padding(top = metrics.labelGap))
    }
}
