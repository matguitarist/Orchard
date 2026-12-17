package io.github.matguitarist.orchard.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import io.github.matguitarist.orchard.ui.theme.AppsLayout
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.orchard.data.AppsList
import io.github.matguitarist.orchard.data.Profile
import io.github.matguitarist.orchard.data.ProfileState
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import io.github.matguitarist.orchard.ui.theme.Platter
import io.github.matguitarist.orchard.ui.theme.Surface

/**
 * One UI's Apps screen (S-063): a swipe up opens every app, A to Z, in pages that turn sideways, over the
 * frosted wallpaper. The bar on top opens Orchard's Search; a swipe down, Back or Home closes it. Holding an
 * app opens its menu, and moving on carries it to the page under, as from the App Library (S-058).
 */
@Composable
fun AppsScreen(
    c: HomeController,
    apps: Map<AppKey, AppEntry>,
    profiles: List<ProfileState>,
    hidden: Set<AppKey>,
    look: GlassLook,
    metrics: HomeMetrics,
    safeTop: Dp,
) {
    val motion = LocalOrchardTheme.current.motion
    AnimatedVisibility(
        c.appsOpen,
        enter = fadeIn(motion.fadeIn.spec()) + slideInVertically(motion.slideIn.spec()) { it / 12 },
        exit = fadeOut(motion.fadeOut.spec()) + slideOutVertically(motion.slideOut.spec()) { it / 12 },
    ) {
        BackHandler { c.appsOpen = false }
        val s = metrics.scale
        val title = stringResource(R.string.apps_title)
        val ink = if (look.dark) Color.White else Color(0xFF1C1C1E)
        val tabs = remember(profiles) { AppsList.tabs(profiles) }
        var chosen by remember { mutableIntStateOf(0) }
        val tab = tabs.getOrElse(chosen) { tabs.first() }
        val columns = metrics.grid.columns
        val list = remember(apps, hidden, tab) {
            AppsList.sorted(AppsList.of(apps.values.toList(), tab, hidden, { it.key }, { it.profile })) { it.label }
        }
        val pages = AppsList.pages(list, columns * APPS_ROWS)
        // Pixel's and Nothing's drawers scroll; a swipe down closes them only from the top of the list.
        val scroll = LocalOrchardTheme.current.appsLayout == AppsLayout.Scroll
        val grid = rememberLazyGridState()
        Box(
            Modifier
                .fillMaxSize()
                .semantics { paneTitle = title }
                // Down closes; up is left to Android's gesture bar.
                .verticalSwipe(
                    enabled = { c.categoryMenu == null && (!scroll || (grid.firstVisibleItemIndex == 0 && grid.firstVisibleItemScrollOffset == 0)) },
                    takesUp = { false },
                    onSwipe = { up -> if (!up) c.appsOpen = false },
                ),
        ) {
            Platter(Surface.LibraryPanel, look.wallpaper, look.wallpaperX, look.frosted, look.dark, RectangleShape, metrics.glassBlur, Modifier.matchParentSize(), clip = false)
            Column(Modifier.fillMaxSize().padding(top = safeTop + 12.dp).navigationBarsPadding()) {
                // Search takes the whole screen: Apps closes under it.
                SearchBar(ink, metrics) { c.appsOpen = false; c.spotlight = true }
                if (tabs.size > 1) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        tabs.forEachIndexed { i, t ->
                            val selected = t == tab
                            Box(
                                Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) ink.copy(alpha = 0.12f) else Color.Transparent)
                                    .selectable(selected, role = Role.Tab) { chosen = i },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    tabName(t.profile),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(color = ink, fontSize = (15 * s).sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                                )
                            }
                        }
                    }
                }
                if (tab.locked) {
                    // A paused work profile or locked private space: its apps can't be read until it's on again.
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(if (tab.profile == Profile.Work) R.string.profile_work_resume else R.string.profile_private_unlock),
                            style = TextStyle(color = ink, fontSize = (17 * s).sp, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(ink.copy(alpha = 0.12f))
                                .clickable(role = Role.Button) { c.actions.setProfileLocked(tab.profile, false) }
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                        )
                    }
                } else if (scroll) {
                    LazyVerticalGrid(
                        GridCells.Fixed(columns),
                        Modifier.weight(1f).fillMaxWidth(),
                        state = grid,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                    ) {
                        items(list, key = { it.key.toString() }) { app ->
                            AppCell(c, app, ink, metrics, Modifier.height(metrics.iconSize + 48.dp))
                        }
                    }
                } else {
                    key(tab) {
                        val pager = rememberPagerState { pages.size }
                        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1) { p ->
                            AppsPage(c, pages.getOrElse(p) { emptyList() }, columns, ink, metrics)
                        }
                        Dots(pages.size, pager.currentPage, ink)
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchBar(ink: Color, metrics: HomeMetrics, onClick: () -> Unit) {
    val s = metrics.scale
    val label = stringResource(R.string.apps_search)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height((48 * s).dp)
            .clip(RoundedCornerShape(50))
            .background(ink.copy(alpha = 0.08f))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MagnifierGlyph(ink.copy(alpha = 0.6f), Modifier.size((18 * s).dp))
        Spacer(Modifier.width(10.dp))
        Text(label, maxLines = 1, style = TextStyle(color = ink.copy(alpha = 0.6f), fontSize = (16 * s / LocalDensity.current.fontScale).sp))
    }
}

/** One page: [columns] apps across, [APPS_ROWS] down, each with its name under it in the screen's ink. */
@Composable
private fun AppsPage(c: HomeController, apps: List<AppEntry>, columns: Int, ink: Color, metrics: HomeMetrics) {
    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 12.dp)) {
        apps.chunked(columns).let { rows -> rows + List(APPS_ROWS - rows.size) { emptyList() } }.forEach { row ->
            Row(Modifier.weight(1f).fillMaxWidth()) {
                row.forEach { app -> AppCell(c, app, ink, metrics, Modifier.weight(1f).fillMaxHeight()) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** An app on the Apps screen: its icon, which opens it or, held, its menu; its name under it in the screen's ink. */
@Composable
private fun AppCell(c: HomeController, app: AppEntry, ink: Color, metrics: HomeMetrics, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        LibraryIcon(app, c::open, Modifier.size(metrics.iconSize), onLongPress = { a, r -> c.categoryMenu = CategoryMenu(a, r) })
        Spacer(Modifier.height(6.dp))
        Text(
            app.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = TextStyle(color = ink, fontSize = (metrics.labelFont.value / LocalDensity.current.fontScale).sp, fontFamily = LocalOrchardTheme.current.type.label),
            modifier = Modifier.padding(horizontal = 4.dp).clearAndSetSemantics {},
        )
    }
}

@Composable
private fun Dots(count: Int, current: Int, ink: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        if (count > 1) repeat(count) { i ->
            Canvas(Modifier.size(7.dp).clearAndSetSemantics {}) { drawCircle(ink.copy(alpha = if (i == current) 0.85f else 0.25f)) }
        }
    }
}

@Composable
private fun tabName(profile: Profile): String = stringResource(
    when (profile) {
        Profile.Personal -> R.string.apps_tab_personal
        Profile.Work -> R.string.library_work
        Profile.Private -> R.string.library_private
    },
)

/** Rows of apps on a page of the Apps screen. */
private const val APPS_ROWS = 6
