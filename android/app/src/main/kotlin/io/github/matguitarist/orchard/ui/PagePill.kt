package io.github.matguitarist.orchard.ui


import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import io.github.matguitarist.orchard.ui.theme.Platter
import io.github.matguitarist.orchard.ui.theme.Surface
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The glass capsule above the dock (S-006): "Search" at rest, one dot per page while swiping.
 * Tapping "Search" opens Search (S-049). TalkBack reads "Page 2 of 3" and moves between
 * pages with swipes up and down.
 */
@Composable
fun PagePill(
    pageCount: Int,
    currentPage: Int,
    position: () -> Float,
    showDots: Boolean,
    onPage: (Int) -> Unit,
    wallpaper: ImageBitmap?,
    wallpaperX: () -> Float,
    frosted: Boolean,
    dark: Boolean,
    metrics: HomeMetrics,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {},
) {
    val search = stringResource(R.string.pill_search)
    val pageText = stringResource(R.string.page_of, currentPage + 1, pageCount)
    Box(
        modifier.clearAndSetSemantics {
            contentDescription = if (showDots) pageText else search
            if (!showDots) onClick(label = null, action = { onSearch(); true })
            stateDescription = pageText
            progressBarRangeInfo = ProgressBarRangeInfo(
                currentPage.toFloat(), 0f..(pageCount - 1).coerceAtLeast(0).toFloat(), steps = (pageCount - 2).coerceAtLeast(0),
            )
            setProgress { target ->
                val page = target.roundToInt().coerceIn(0, pageCount - 1)
                if (page != currentPage) onPage(page)
                true
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        // One glass that morphs from the pill into the dots, as on iOS: only its size moves and its contents fade,
        // so a swipe's first frames don't build a second platter and its layers.
        val shape = RoundedCornerShape(50)
        val width by animateDpAsState(if (showDots) metrics.dotsWidth(pageCount) else metrics.pillWidth, LocalOrchardTheme.current.motion.pillMorph.spec(), label = "pillWidth")
        val height by animateDpAsState(if (showDots) metrics.dotsHeight else metrics.pillHeight, LocalOrchardTheme.current.motion.pillMorph.spec(), label = "pillHeight")
        val dots by animateFloatAsState(if (showDots) 1f else 0f, LocalOrchardTheme.current.motion.pillMorph.spec(), label = "pillDots")
        Box(
            if (showDots) Modifier else Modifier.clip(shape).clickable(onClick = onSearch),
            contentAlignment = Alignment.Center,
        ) {
            Platter(Surface.Pill, wallpaper, wallpaperX, frosted, dark, shape, metrics.clearGlass, Modifier.width(width).height(height))
            if (dots < 1f) Box(Modifier.graphicsLayer { alpha = 1f - dots }) { SearchLabel(search, metrics) }
            if (dots > 0f) Box(Modifier.graphicsLayer { alpha = dots }) { Dots(pageCount, position, onPage, metrics) }
        }
    }
}

@Composable
private fun SearchLabel(text: String, metrics: HomeMetrics) {
    val fontScale = LocalDensity.current.fontScale
    Row(verticalAlignment = Alignment.CenterVertically) {
        MagnifierGlyph(PillInk, Modifier.size(metrics.pillGlyph))
        Spacer(Modifier.width(metrics.pillGap))
        Text(
            text,
            maxLines = 1,
            style = TextStyle(color = PillInk, fontSize = (metrics.labelFont.value / fontScale).sp),
        )
    }
}

@Composable
private fun Dots(pageCount: Int, position: () -> Float, onPage: (Int) -> Unit, metrics: HomeMetrics) {
    Row(horizontalArrangement = Arrangement.spacedBy(metrics.dotGap), verticalAlignment = Alignment.CenterVertically) {
        repeat(pageCount) { page ->
            Box(
                Modifier
                    .size(metrics.dotSize)
                    .clickable(remember { MutableInteractionSource() }, indication = null) { onPage(page) },
            ) {
                val accent = LocalOrchardTheme.current.dotAccent
                Canvas(Modifier.matchParentSize()) {
                    // The current page's dot is white (Nothing: red); it fades to the others' grey as the page slides away.
                    val near = (1f - abs(position() - page)).coerceIn(0f, 1f)
                    if (accent == null) drawCircle(Color.White.copy(alpha = 0.35f + 0.65f * near))
                    else drawCircle(androidx.compose.ui.graphics.lerp(Color.White.copy(alpha = 0.35f), accent, near))
                }
            }
        }
    }
}

private val PillInk = Color.White.copy(alpha = 0.85f)

/** A magnifying glass: a ring and a short handle down to the right. */
@Composable
fun MagnifierGlyph(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.14f
        val r = size.minDimension * 0.34f
        val c = Offset(r + stroke / 2, r + stroke / 2)
        drawCircle(color, radius = r, center = c, style = Stroke(stroke))
        val start = Offset(c.x + r * 0.72f, c.y + r * 0.72f)
        drawLine(color, start, Offset(size.width - stroke / 2, size.height - stroke / 2), stroke, StrokeCap.Round)
    }
}
