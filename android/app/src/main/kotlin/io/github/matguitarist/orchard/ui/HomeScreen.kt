package io.github.matguitarist.orchard.ui

import android.app.ActivityOptions
import android.app.WallpaperManager
import android.graphics.Rect
import android.os.Bundle
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.HomeContent
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.WallpaperScroll
import io.github.matguitarist.orchard.ui.theme.ContinuousRoundedShape
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The Home pages, the pill and the dock, laid out with the iOS 27 measurements (docs/METRICS.md) scaled
 * to this screen. What sits where comes from the saved layout (S-003). Pages follow the finger, settle
 * with a spring and bounce at the ends (S-006); the wallpaper pans one step per page.
 */
@Composable
fun HomeScreen(
    home: HomeContent,
    homePresses: Int,
    wallpaper: ImageBitmap?,
    frostedGlass: Boolean,
    onOpen: (AppEntry, Rect, Bundle) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    val pageCount = home.pages.size
    val pager = rememberPagerState { pageCount }
    val position = { pager.currentPage + pager.currentPageOffsetFraction }
    val wallpaperX = { WallpaperScroll.offset(position(), pageCount) }
    val scope = rememberCoroutineScope()
    val overscroll = remember { RubberBandOverscroll() }
    ReportWallpaperOffsets(pager, pageCount)
    LaunchedEffect(homePresses) { if (homePresses > 0) pager.animateScrollToPage(0) }

    // The pill turns into page dots while the pages move, and back a moment after they stop, as on iOS.
    var showDots by remember { mutableStateOf(false) }
    LaunchedEffect(pager.isScrollInProgress) {
        if (pager.isScrollInProgress) showDots = true else { delay(DOTS_LINGER_MS); showDots = false }
    }

    BoxWithConstraints(modifier) {
        val metrics = remember(maxWidth) { HomeMetrics(maxWidth.value) }
        val safeTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        // Orchard's copy of the wallpaper; without it the system wallpaper shows through the window.
        wallpaper?.let { WallpaperCopy(it, wallpaperX, Modifier.fillMaxSize()) }
        HorizontalPager(
            pager,
            Modifier.fillMaxSize(),
            flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = spring(dampingRatio = 1f, stiffness = 350f)),
            overscrollEffect = overscroll,
        ) { index ->
            // Each page draws into its own layer, so sliding it only moves the layer.
            Box(Modifier.fillMaxSize().graphicsLayer().padding(top = safeTop + metrics.gridTopBelowSafeArea)) {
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
        PagePill(
            pageCount = pageCount,
            currentPage = pager.currentPage,
            position = position,
            showDots = showDots,
            onPage = { scope.launch { pager.animateScrollToPage(it) } },
            wallpaper = wallpaper,
            wallpaperX = wallpaperX,
            frosted = frostedGlass,
            dark = dark,
            metrics = metrics,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = metrics.pillBottom),
        )
        // The dock stays still while the pages slide.
        GlassPlatter(
            wallpaper = wallpaper,
            wallpaperX = wallpaperX,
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

/** Tells Android where the pages are, so the system wallpaper (and a live one) pans in the same steps. */
@Composable
private fun ReportWallpaperOffsets(pager: PagerState, pageCount: Int) {
    val view = LocalView.current
    val context = LocalContext.current
    LaunchedEffect(pageCount) {
        val manager = WallpaperManager.getInstance(context)
        manager.setWallpaperOffsetSteps(WallpaperScroll.step(pageCount), 1f)
        snapshotFlow { WallpaperScroll.offset(pager.currentPage + pager.currentPageOffsetFraction, pageCount) }
            .collect { x -> view.windowToken?.let { manager.setWallpaperOffsets(it, x, 0.5f) } }
    }
}

private const val DOTS_LINGER_MS = 900L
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
    // Where the icon is, read only when it's tapped (not on every frame of a swipe).
    val placed = remember { arrayOfNulls<LayoutCoordinates>(1) }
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
                .onPlaced { placed[0] = it }
                .clip(ContinuousRoundedShape.Icon)
                // Darken only the icon's own pixels, not the clear corners around a round icon.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    if (dim > 0f) drawRect(Color.Black.copy(alpha = dim), blendMode = BlendMode.SrcAtop)
                }
                .clickable(interactionSource = interaction, indication = null) {
                    val b = placed[0]?.takeIf { it.isAttached }?.boundsInWindow()
                    val bounds = if (b == null) Rect() else Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                    val options = ActivityOptions.makeScaleUpAnimation(view, bounds.left, bounds.top, bounds.width(), bounds.height())
                    onOpen(app, bounds, options.toBundle())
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
            // The label is already read through the image's description.
            modifier = Modifier.padding(top = metrics.labelGap, start = 2.dp, end = 2.dp).clearAndSetSemantics {},
        )
    }
}
