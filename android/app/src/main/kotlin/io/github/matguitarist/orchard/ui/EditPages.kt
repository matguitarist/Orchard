package io.github.matguitarist.orchard.ui


import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import io.github.matguitarist.orchard.ui.theme.Platter
import io.github.matguitarist.orchard.ui.theme.Surface
import io.github.matguitarist.orchard.ui.theme.LocalIconShape
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.orchard.data.FolderKey
import io.github.matguitarist.orchard.data.HomeLayout
import io.github.matguitarist.orchard.data.Place
import io.github.matguitarist.orchard.data.ShortcutKey
import io.github.matguitarist.orchard.data.WidgetKey
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Edit Pages as the owner arranges it (S-020): every page in order, and which are checked. */
class PagesDraft(layout: HomeLayout) {
    val order = mutableStateListOf<Int>().apply { addAll(0 until layout.allPages) }
    var shown by mutableStateOf((0 until layout.pageCount).toSet())
}

/**
 * Edit Pages (S-020), from the edit menu: a thumbnail of every page, shown or hidden, with a check under it.
 * Unchecking hides a page, which keeps its icons; a long press then a drag reorders. Done, Back, Home or a tap
 * on the background apply it and go back to edit mode.
 */
@Composable
fun EditPages(c: HomeController, look: GlassLook, metrics: HomeMetrics, safeTop: Dp) {
    var last by remember { mutableStateOf(c.pagesDraft) }
    c.pagesDraft?.let { last = it }
    val draft = last ?: return
    AnimatedVisibility(c.pagesDraft != null, enter = fadeIn(LocalOrchardTheme.current.motion.fadeIn.spec()), exit = fadeOut(LocalOrchardTheme.current.motion.fadeOut.spec())) {
        BackHandler { c.closeEditPages() }
        val density = LocalDensity.current
        val haptics = LocalHapticFeedback.current
        val context = LocalContext.current
        val screen = LocalConfiguration.current
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (look.dark) 0.35f else 0.18f))
                .clickable(remember { MutableInteractionSource() }, indication = null) { c.closeEditPages() },
        ) {
            GlassCapsuleButton(
                stringResource(R.string.done), look, metrics, onClick = { c.closeEditPages() }, bold = true,
                modifier = Modifier.align(Alignment.TopEnd).padding(end = metrics.topButtonRight).offset(y = safeTop + 4.dp - (48.dp - metrics.topButtonHeight) / 2),
            )
            BoxWithConstraints(Modifier.fillMaxSize().padding(top = safeTop + 64.dp, bottom = 32.dp, start = 24.dp, end = 24.dp)) {
                val count = draft.order.size
                val columns = 3
                val rows = ceil(count / columns.toFloat()).toInt().coerceAtLeast(1)
                val gap = 20.dp
                val checkArea = 44.dp
                // Each thumbnail is the page above the dock, scaled to fit three across and every row on screen.
                val pageAspect = (screen.screenHeightDp - (metrics.dockHeight + metrics.dockBottomInset).value) / screen.screenWidthDp
                val byWidth = (maxWidth - gap * (columns - 1)) / columns
                val byHeight = ((maxHeight - (gap + checkArea) * rows) / rows) / pageAspect
                val thumbW = minOf(byWidth, byHeight)
                val thumbH = thumbW * pageAspect
                val rowWidth = thumbW * columns + gap * (columns - 1)
                val left0 = (maxWidth - rowWidth) / 2
                fun slot(i: Int): Offset = with(density) {
                    Offset((left0 + (thumbW + gap) * (i % columns)).toPx(), ((thumbH + checkArea + gap) * (i / columns)).toPx())
                }
                var dragging by remember { mutableStateOf<Int?>(null) }
                var dragOffset by remember { mutableStateOf(Offset.Zero) }
                val f = thumbW / screen.screenWidthDp.dp
                val moveEarlier = stringResource(R.string.move_earlier)
                val moveLater = stringResource(R.string.move_later)

                draft.order.toList().forEachIndexed { index, page ->
                    key(page) {
                        val isShown = page in draft.shown
                        val target = slot(index)
                        val animated by animateIntOffsetAsState(
                            IntOffset(target.x.roundToInt(), target.y.roundToInt()),
                            LocalOrchardTheme.current.motion.itemMove.spec(), label = "thumb",
                        )
                        val lifted = dragging == page
                        Box(
                            Modifier
                                .offset { if (lifted) IntOffset((target.x + dragOffset.x).roundToInt(), (target.y + dragOffset.y).roundToInt()) else animated }
                                .graphicsLayer { if (lifted) { scaleX = 1.06f; scaleY = 1.06f }; shadowElevation = if (lifted) 12f else 0f }
                                .size(thumbW, thumbH + checkArea),
                        ) {
                            PageThumbnail(
                                c, page, f, metrics, safeTop, look, dimmed = !isShown,
                                modifier = Modifier
                                    .size(thumbW, thumbH)
                                    .pointerInput(draft, page) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                dragging = page; dragOffset = Offset.Zero
                                            },
                                            onDragEnd = { dragging = null; dragOffset = Offset.Zero },
                                            onDragCancel = { dragging = null; dragOffset = Offset.Zero },
                                        ) { change, amount ->
                                            change.consume()
                                            dragOffset += amount
                                            val from = draft.order.indexOf(page)
                                            val here = slot(from) + dragOffset + Offset(thumbW.toPx() / 2, thumbH.toPx() / 2)
                                            val to = (0 until draft.order.size).minBy { i ->
                                                val s = slot(i) + Offset(thumbW.toPx() / 2, thumbH.toPx() / 2)
                                                (s - here).getDistanceSquared()
                                            }
                                            if (to != from) {
                                                draft.order.removeAt(from)
                                                draft.order.add(to, page)
                                                // Keep the thumbnail under the finger as its slot changes.
                                                dragOffset -= slot(to) - slot(from)
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                    }
                                    .semantics {
                                        contentDescription = context.getString(R.string.page_of, index + 1, count)
                                        customActions = buildList {
                                            if (index > 0) add(CustomAccessibilityAction(moveEarlier) { draft.order.removeAt(index); draft.order.add(index - 1, page); true })
                                            if (index < count - 1) add(CustomAccessibilityAction(moveLater) { draft.order.removeAt(index); draft.order.add(index + 1, page); true })
                                        }
                                    },
                            )
                            CheckCircle(
                                checked = isShown,
                                label = context.getString(R.string.edit_pages_show, index + 1),
                                modifier = Modifier.align(Alignment.BottomCenter),
                            ) {
                                // The last shown page can't be hidden.
                                draft.shown = if (isShown) (draft.shown - page).ifEmpty { draft.shown } else draft.shown + page
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One page, small: the glass of the page and its icons where they sit. */
@Composable
private fun PageThumbnail(
    c: HomeController,
    page: Int,
    f: Float,
    metrics: HomeMetrics,
    safeTop: Dp,
    look: GlassLook,
    dimmed: Boolean,
    modifier: Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .graphicsLayer { alpha = if (dimmed) 0.55f else 1f }
            .clip(shape)
            .border(1.dp, Color.White.copy(alpha = 0.35f), shape)
            // Taps on a thumbnail don't close Edit Pages.
            .clickable(remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Platter(Surface.EditPages, look.wallpaper, look.wallpaperX, look.frosted, look.dark, shape, metrics.glassBlur, Modifier.matchParentSize())
        val icon = metrics.iconSize * f
        c.layout.page(page).forEach { item ->
            val cell = item.place as? Place.Cell ?: return@forEach
            val at = Modifier
                .offset(metrics.iconLeft(cell.x) * f, (safeTop + metrics.gridTopBelowSafeArea + metrics.iconTop(cell.y)) * f)
                .size(icon)
                .clip(LocalIconShape.current)
            when (val k = item.key) {
                is AppKey -> c.apps[k]?.let { Image(it.icon, contentDescription = null, modifier = at) }
                is ShortcutKey -> c.shortcuts[k]?.icon?.let { Image(it, contentDescription = null, modifier = at) }
                // A widget, as a plain tile of its size.
                is WidgetKey -> c.layout.widgets[k]?.let { w ->
                    Box(
                        Modifier
                            .offset((metrics.iconLeft(cell.x) - metrics.widgetOutset) * f, (safeTop + metrics.gridTopBelowSafeArea + metrics.iconTop(cell.y) - metrics.widgetOutset) * f)
                            .size(metrics.widgetWidth(w.size.columns) * f, metrics.widgetHeight(w.size.rows) * f)
                            .clip(RoundedCornerShape(metrics.widgetCorner * f))
                            .background(Color.White.copy(alpha = 0.35f)),
                    )
                }
                is FolderKey -> Box(at.background(Color.White.copy(alpha = 0.35f))) {
                    // A folder shows its first four apps, small.
                    c.layout.folders[k]?.apps.orEmpty().take(4).forEachIndexed { i, a ->
                        c.apps[a]?.let { e ->
                            Image(
                                e.icon, contentDescription = null,
                                modifier = Modifier
                                    .offset(icon * (0.12f + 0.42f * (i % 2)), icon * (0.12f + 0.42f * (i / 2)))
                                    .size(icon * 0.34f)
                                    .clip(LocalIconShape.current),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The check under a page: filled when the page shows, an empty ring when it's hidden. */
@Composable
private fun CheckCircle(checked: Boolean, label: String, modifier: Modifier, onToggle: () -> Unit) {
    Box(
        modifier
            .size(44.dp)
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Checkbox, onClick = onToggle)
            .semantics {
                contentDescription = label
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(26.dp)) {
            if (checked) {
                drawCircle(CheckBlue)
                val path = Path().apply {
                    moveTo(size.width * 0.28f, size.height * 0.52f)
                    lineTo(size.width * 0.44f, size.height * 0.68f)
                    lineTo(size.width * 0.73f, size.height * 0.36f)
                }
                drawPath(path, Color.White, style = Stroke(width = size.width * 0.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            } else {
                drawCircle(Color.Black.copy(alpha = 0.15f))
                drawCircle(Color.White.copy(alpha = 0.85f), style = Stroke(width = size.width * 0.07f))
            }
        }
    }
}

private val CheckBlue = Color(0xFF0A84FF)
