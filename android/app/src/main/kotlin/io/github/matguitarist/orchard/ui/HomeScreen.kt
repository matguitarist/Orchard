package io.github.matguitarist.orchard.ui

import android.app.ActivityOptions
import android.graphics.Rect
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.AppsRepository
import io.github.matguitarist.orchard.data.COLUMNS
import io.github.matguitarist.orchard.data.paginate
import io.github.matguitarist.orchard.ui.theme.ContinuousRoundedShape
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/**
 * The Home pages, laid out with the iOS 27 measurements (docs/METRICS.md) scaled to this screen.
 * Every app A to Z for now; the saved layout (S-003, S-007) and the dock (S-005) come next.
 */
@Composable
fun HomeScreen(apps: List<AppEntry>, modifier: Modifier = Modifier) {
    val pages = remember(apps) { paginate(apps) }
    val pager = rememberPagerState { pages.size }
    BoxWithConstraints(modifier) {
        val metrics = remember(maxWidth) { HomeMetrics(maxWidth.value) }
        val safeTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        HorizontalPager(pager, Modifier.fillMaxSize()) { index ->
            Box(Modifier.fillMaxSize().padding(top = safeTop + metrics.gridTopBelowSafeArea)) {
                pages[index].forEachIndexed { i, app ->
                    AppIcon(
                        app, metrics,
                        Modifier.offset(
                            x = metrics.iconLeft(i % COLUMNS) - (metrics.columnPitch - metrics.iconSize) / 2,
                            y = metrics.iconTop(i / COLUMNS),
                        ),
                    )
                }
            }
        }
    }
}

/** One app: the icon image in the continuous shape, and its label under it, centered in a column-wide cell. */
@Composable
private fun AppIcon(app: AppEntry, metrics: HomeMetrics, modifier: Modifier) {
    val context = LocalContext.current
    val view = LocalView.current
    val repo = remember { AppsRepository(context.applicationContext) }
    val bounds = remember { Rect() }
    Column(
        modifier.width(metrics.columnPitch),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            app.icon,
            contentDescription = app.label,
            modifier = Modifier
                .size(metrics.iconSize)
                .onGloballyPositioned { c ->
                    val b = c.boundsInWindow()
                    bounds.set(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                }
                .clip(ContinuousRoundedShape.Icon)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    val options = ActivityOptions.makeScaleUpAnimation(view, bounds.left, bounds.top, bounds.width(), bounds.height())
                    repo.launch(app, Rect(bounds), options.toBundle())
                },
        )
        Text(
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
            modifier = Modifier.padding(top = metrics.labelGap, start = 2.dp, end = 2.dp),
        )
    }
}
