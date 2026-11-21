package io.github.matguitarist.orchard.ui

import android.app.ActivityOptions
import android.graphics.Rect
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import android.os.Bundle
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.matguitarist.orchard.HomeContent
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.ui.theme.ContinuousRoundedShape
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/**
 * The Home pages and the dock, laid out with the iOS 27 measurements (docs/METRICS.md) scaled to this
 * screen. What sits where comes from the saved layout (S-003). The dock's glass platter is S-005.
 */
@Composable
fun HomeScreen(
    home: HomeContent,
    wallpaper: ImageBitmap?,
    frostedGlass: Boolean,
    onOpen: (AppEntry, Rect, Bundle) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    val pager = rememberPagerState { home.pages.size }
    BoxWithConstraints(modifier) {
        val metrics = remember(maxWidth) { HomeMetrics(maxWidth.value) }
        val safeTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        HorizontalPager(pager, Modifier.fillMaxSize()) { index ->
            Box(Modifier.fillMaxSize().padding(top = safeTop + metrics.gridTopBelowSafeArea)) {
                home.pages.getOrNull(index).orEmpty().forEach { placed ->
                    AppIcon(
                        placed.app, metrics, onOpen, showLabel = true,
                        modifier = Modifier.offset(
                            x = metrics.iconLeft(placed.x) - (metrics.columnPitch - metrics.iconSize) / 2,
                            y = metrics.iconTop(placed.y),
                        ),
                    )
                }
            }
        }
        // The dock stays still while the pages slide.
        GlassPlatter(
            wallpaper = wallpaper,
            frosted = frostedGlass,
            dark = dark,
            shape = ContinuousRoundedShape.Dock,
            blur = metrics.glassBlur,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = metrics.dockSideInset, end = metrics.dockSideInset, bottom = metrics.dockBottomInset)
                .fillMaxWidth()
                .height(metrics.dockHeight),
        )
        home.dock.forEachIndexed { slot, app ->
            AppIcon(
                app, metrics, onOpen, showLabel = false,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(
                        x = metrics.dockIconLeft(slot, home.dock.size) - (metrics.columnPitch - metrics.iconSize) / 2,
                        y = -metrics.dockIconBottom,
                    ),
            )
        }
    }
}

private const val PRESSED_DIM = 0.35f
private const val RELEASE_MS = 200

/** One app: the icon image in the continuous shape, and its label under it, centered in a column-wide cell. */
@Composable
private fun AppIcon(
    app: AppEntry,
    metrics: HomeMetrics,
    onOpen: (AppEntry, Rect, Bundle) -> Unit,
    showLabel: Boolean,
    modifier: Modifier,
) {
    val view = LocalView.current
    // TalkBack reads the label, plus "work" for an app of the work profile; a double-tap opens it.
    val description = if (app.isWork) stringResource(R.string.app_work_description, app.label) else app.label
    val bounds = remember { Rect() }
    val interaction = remember { MutableInteractionSource() }
    // iOS darkens a pressed icon at once and lets it come back on release.
    val pressed by interaction.collectIsPressedAsState()
    val dim by animateFloatAsState(
        targetValue = if (pressed) PRESSED_DIM else 0f,
        animationSpec = if (pressed) snap() else tween(RELEASE_MS),
        label = "dim",
    )
    Column(
        modifier.width(metrics.columnPitch),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            app.icon,
            contentDescription = description,
            modifier = Modifier
                .size(metrics.iconSize)
                .onGloballyPositioned { c ->
                    val b = c.boundsInWindow()
                    bounds.set(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                }
                .clip(ContinuousRoundedShape.Icon)
                // Darken only the icon's own pixels, not the clear corners around a round icon.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    if (dim > 0f) drawRect(Color.Black.copy(alpha = dim), blendMode = BlendMode.SrcAtop)
                }
                .clickable(interactionSource = interaction, indication = null) {
                    val options = ActivityOptions.makeScaleUpAnimation(view, bounds.left, bounds.top, bounds.width(), bounds.height())
                    onOpen(app, Rect(bounds), options.toBundle())
                },
        )
        if (showLabel) Text(
            app.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = TextStyle(
                color = Color.White, fontWeight = FontWeight.Normal, letterSpacing = (-0.1).sp,
                // iOS keeps Home labels at 12 pt whatever the text size setting, so undo the font scale.
                fontSize = (metrics.labelFont.value / LocalDensity.current.fontScale).sp,
                shadow = Shadow(Color(0x59000000), blurRadius = 3f),
            ),
            modifier = Modifier.padding(top = metrics.labelGap, start = 2.dp, end = 2.dp).clearAndSetSemantics {},
        )
    }
}
