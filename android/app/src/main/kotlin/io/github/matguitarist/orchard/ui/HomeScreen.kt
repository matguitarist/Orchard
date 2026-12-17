package io.github.matguitarist.orchard.ui

import io.github.matguitarist.orchard.ui.theme.AppsScreen
import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import io.github.matguitarist.orchard.ui.theme.PageIndicator
import io.github.matguitarist.orchard.ui.theme.Platter
import io.github.matguitarist.orchard.ui.theme.Surface
import io.github.matguitarist.androidlib.glass.LocalWallpaperZoom
import io.github.matguitarist.androidlib.glass.WallpaperCopy

import io.github.matguitarist.orchard.data.IconLook
import io.github.matguitarist.orchard.data.IconSize
import io.github.matguitarist.orchard.ui.theme.LocalLargeIcons
import androidx.compose.runtime.CompositionLocalProvider
import android.graphics.RectF
import io.github.matguitarist.orchard.data.IconStyle
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import io.github.matguitarist.orchard.data.ShortcutEntry
import io.github.matguitarist.orchard.data.ShortcutKey
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.round

import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.orchard.data.AppLibrary
import io.github.matguitarist.orchard.data.LaunchStats
import io.github.matguitarist.orchard.data.LibraryApp
import io.github.matguitarist.orchard.data.ProfileState
import io.github.matguitarist.orchard.data.HomeLayout
import io.github.matguitarist.orchard.data.ItemKey
import io.github.matguitarist.orchard.data.Place
import io.github.matguitarist.orchard.data.WallpaperScroll
import io.github.matguitarist.orchard.system.NotificationShade
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The Home pages, the pill and the dock, laid out with the iOS 27 measurements (docs/METRICS.md) scaled
 * to this screen. What sits where comes from the saved layout (S-003). Pages settle with a spring and
 * bounce at the ends (S-006). A long press opens an icon's menu; edit mode moves items between cells,
 * pages and the dock (S-007), and makes folders (S-012). The rules live in [HomeController].
 */
@Composable
fun HomeScreen(
    layout: HomeLayout,
    apps: Map<AppKey, AppEntry>,
    editing: Boolean,
    homePresses: Int,
    wallpaper: ImageBitmap?,
    frostedGlass: Boolean,
    actions: HomeActions,
    modifier: Modifier = Modifier,
    /** Which apps the owner opens: the App Library's order and Suggestions (S-015). */
    launches: Map<AppKey, LaunchStats> = emptyMap(),
    /** The shortcuts pinned to the pages (S-018). */
    shortcuts: Map<ShortcutKey, ShortcutEntry> = emptyMap(),
    /** Filled in with where each icon is, for swiping home into it (S-009). */
    icons: IconLocator? = null,
    /** How icons are drawn, and whether Customize is open (M4). */
    iconStyle: IconStyle = IconStyle(),
    customizing: Boolean = false,
    /** The work profile and private space, for their App Library tiles (S-042). */
    profiles: List<ProfileState> = emptyList(),
    /** The wallpaper slides with the pages (S-046). */
    panWallpaper: Boolean = false,
    /** Settings › Show App Names: off, the pages' icons go without their names. */
    showLabels: Boolean = true,
) {
    val dark = isSystemInDarkTheme()
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // "Remove animations" in Android's accessibility settings stops the jiggle, and folders fade instead of zooming (S-039).
    val reduceMotion = rememberReduceMotion()

    val c = remember { HomeController(scope, haptics) }
    c.reduceMotion = reduceMotion
    val theme = LocalOrchardTheme.current
    c.motion = theme.motion
    // The wallpaper zooms in as an app opens and settles when Orchard shows again (S-040); not with Remove animations.
    val zoom = LocalWallpaperZoom.current
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    c.onLaunch = {
        if (!reduceMotion) scope.launch {
            zoom.launch()
            // An app that didn't open leaves Orchard in front: settle back.
            delay(LAUNCH_SETTLE_MS)
            if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) zoom.settle()
        }
    }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_STOP) {
        if (!reduceMotion) scope.launch { zoom.away() }
    }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_START) {
        scope.launch { zoom.settle() }
    }
    // Kept current on every composition, like rememberUpdatedState: the gesture handler reads them later.
    c.layout = layout
    c.apps = apps
    c.shortcuts = shortcuts
    c.editing = editing
    c.actions = actions
    c.customizing = customizing
    // The App Library is the page past the last one, out of reach in edit mode (S-015).
    // An app picked up there keeps it until the pages have slid back under it (S-058).
    // One UI has no App Library page: its apps are on the Apps screen (S-063).
    val libraryPage = LocalOrchardTheme.current.appsScreen == AppsScreen.Library
    val pager = rememberPagerState { c.pageCount + if ((c.editing && !c.leavingLibrary) || !libraryPage) 0 else 1 }
    c.pager = pager
    val libraryShare = remember(pager) { { (pager.currentPage + pager.currentPageOffsetFraction - (c.pageCount - 1)).coerceIn(0f, 1f) } }
    c.libraryShare = libraryShare
    val onLibrary by remember { derivedStateOf { !c.editing && libraryShare() > 0.98f } }
    val tiles = remember(apps, launches, profiles, layout.hidden) {
        AppLibrary.tiles(apps.values.map { LibraryApp(it.key, it.category, it.installedAt, it.profile) }, launches, System.currentTimeMillis(), profiles, layout.hidden)
    }

    // iOS keeps the wallpaper still while the pages slide; Settings can make it pan, the App Library included (S-046).
    val panPages = { pager.pageCount }
    // Still, it reads nothing: every glass surface reads it while drawing, and a read of the pager redrew them all on every frame of a swipe.
    val wallpaperX: () -> Float = remember(pager, panWallpaper) {
        if (panWallpaper) { { WallpaperScroll.of(pager.currentPage + pager.currentPageOffsetFraction, panPages(), true) } } else { { WallpaperScroll.of(0f, 1, false) } }
    }
    val look = GlassLook(wallpaper, wallpaperX, frostedGlass, dark, clear = iconStyle.look == IconLook.Clear)
    ReportWallpaperOffsets(pager, panWallpaper)
    LaunchedEffect(homePresses) {
        if (homePresses == 0) return@LaunchedEffect
        // Home closes an open folder first, as on iOS.
        if (!c.closeTopmost()) pager.animateScrollToPage(0)
    }

    c.wobble = if (editing && !reduceMotion) {
        rememberInfiniteTransition(label = "jiggle").animateFloat(
            0f, 1f, infiniteRepeatable(LocalOrchardTheme.current.motion.jiggle.spec()), label = "jiggle",
        )
    } else null

    // Held over another item for 400 ms, a dragged app arms a folder (S-012).
    val drag = c.drag
    val hover = drag?.hover
    LaunchedEffect(drag, hover) {
        drag ?: return@LaunchedEffect
        drag.armed = false
        if (hover == null) return@LaunchedEffect
        delay(MERGE_HOLD_MS)
        drag.armed = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    // The others move aside once the finger rests a moment: collected via snapshotFlow so dragging never recomposes HomeScreen.
    LaunchedEffect(c) {
        snapshotFlow { c.drag?.let { d -> Triple(d, d.pending, d.finger) } }.collectLatest { state ->
            val (d, p, _) = state ?: return@collectLatest
            if (p == null) return@collectLatest
            delay(REORDER_HOLD_MS)
            c.settleTarget(d, p)
        }
    }

    val moves = rememberAccessibilityMoves(c)

    val largeIcons = iconStyle.size == IconSize.Large
    // Clear icons sit on glass (S-032): their renderer leaves the plate empty for it.
    val iconGlass = if (iconStyle.look == IconLook.Clear && iconStyle.pack == null) {
        GlassLook(wallpaper, wallpaperX, frostedGlass, iconStyle.darkIcons(dark))
    } else null
    CompositionLocalProvider(LocalIconGlass provides iconGlass) {
        BoxWithConstraints(modifier) {
            val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val safeTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val grid = layout.grid
            val metrics = remember(theme, maxWidth, maxHeight, navBar, safeTop, grid) {
                theme.metrics(maxWidth.value, navBar.value, grid, maxHeight.value, safeTop.value)
            }
            val geometry = remember(metrics, safeTop, constraints) {
                HomeGeometry(metrics, density, safeTop, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
            }
            c.geometry = geometry
            val columnInset = with(density) { ((metrics.columnPitch - metrics.iconSize) / 2).toPx() }
            // Collected, not read while composing: a read would recompose the whole screen as each swipe turns the page.
            LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.collect { c.drag?.let(c::retarget) } }

            // Swipe home into the icon (S-009): the dock's icons always show; a page's only when it's the one showing.
            if (icons != null) {
                DisposableEffect(icons, geometry) {
                    icons.find = { app -> c.iconOf(app)?.let { geometry.iconRect(it) }?.let { RectF(it.left, it.top, it.right, it.bottom) } }
                    onDispose { icons.find = { null } }
                }
            }

            // Hold a dragged icon at a side edge for 600 ms to turn the page, adding one past the last.
            val edge by remember {
                derivedStateOf {
                    val d = c.drag ?: return@derivedStateOf 0
                    when {
                        d.finger.x < geometry.edge -> -1
                        d.finger.x > geometry.width - geometry.edge -> 1
                        else -> 0
                    }
                }
            }
            LaunchedEffect(edge) {
                if (edge == 0) return@LaunchedEffect
                while (true) {
                    delay(EDGE_HOLD_MS)
                    // Still sliding away from the App Library.
                    if (c.leavingLibrary) continue
                    val next = pager.currentPage + edge
                    if (next < 0) break
                    if (next >= pager.pageCount) {
                        c.extraPage = true
                        snapshotFlow { pager.pageCount }.first { it > next }
                    }
                    // Its own job: moving off the edge mid-turn must not leave the pages half-way.
                    scope.launch { pager.animateScrollToPage(next) }.join()
                }
            }

            val shown = c.shown
            val hidden = c.hidden
            @Composable
            fun Item(key: ItemKey, showLabel: Boolean, itemModifier: Modifier) = CompositionLocalProvider(LocalLargeIcons provides largeIcons) {
                ItemIcon(c, key, look, metrics, showLabel, moves, itemModifier)
            }

            Box(
                Modifier
                    .fillMaxSize()
                    .verticalSwipe(
                        // A stack of widgets takes its own vertical swipes (S-027).
                        enabled = { at -> !c.editing && !c.today.isOpen && c.gestures.enabled && c.drag == null && libraryShare() == 0f && !c.stackAt(at) },
                        // Up from the page dots, the dock or below belongs to Android's gesture bar, not to Search.
                        takesUp = { at -> at.y < geometry.pillTop },
                        // Up opens Search (S-049), or One UI's Apps (S-063); down, from anywhere, the notification shade (S-010).
                        onSwipe = { up -> if (!up) NotificationShade.expand(context) else if (libraryPage) c.spotlight = true else c.appsOpen = true },
                        key = geometry,
                    )
                    .homeGestures(c.gestures)
                    .libraryDrag(
                        // On the library itself, an opened tile, or its search list.
                        onLibrary = { (onLibrary || c.appsOpen) && !c.spotlight && c.pagesDraft == null && !c.widgetGallery },
                        held = { c.categoryMenu },
                        onPickUp = c::pickUpFromLibrary,
                        onDrag = c::dragTo,
                        onDragEnd = c::drop,
                    ),
            ) {
              // Everything behind an open folder blurs and dims as it zooms open (S-013).
              val folderBlur = with(density) { metrics.glassBlur.toPx() } * 1.4f
              // An App Library tile opened blurs it the same way.
              val groupOpen by animateFloatAsState(if (c.panelOpen) 1f else 0f, LocalOrchardTheme.current.motion.groupFade.spec(), label = "group")
              Box(
                  Modifier
                      .fillMaxSize()
                      .graphicsLayer {
                          val p = maxOf(c.folderZoom.value, groupOpen, c.today.share)
                          if (p > 0.01f) renderEffect = BlurEffect(folderBlur * p, folderBlur * p, TileMode.Clamp)
                      },
              ) {
                // Orchard's copy of the wallpaper; without it the system wallpaper shows through the window.
                // It blurs as the App Library slides in.
                val libraryBlur = with(density) { metrics.glassBlur.toPx() } * 2f
                wallpaper?.let {
                    WallpaperCopy(
                        it, wallpaperX,
                        Modifier.fillMaxSize().graphicsLayer {
                            val p = libraryShare()
                            if (p > 0.01f) renderEffect = BlurEffect(libraryBlur * p, libraryBlur * p, TileMode.Clamp)
                        },
                    )
                }
                HorizontalPager(
                    pager,
                    Modifier.fillMaxSize(),
                    // The pages on either side are built while the screen rests, not on a swipe's first frames, where
                    // a page of icons and names took 10 ms to lay out and 14 ms to record.
                    beyondViewportPageCount = 1,
                    userScrollEnabled = !c.pagerLocked,
                    flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = LocalOrchardTheme.current.motion.pageSettle.spec()),
                    overscrollEffect = remember { RubberBandOverscroll(c.today) { c.motion } },
                ) { index ->
                    if (index >= c.pageCount) {
                        AppLibraryPage(tiles, apps, look, metrics, safeTop, onOpen = c::open, onExpand = { c.libraryGroup = it }, onSearch = { c.librarySearch = true }, onLongPress = { app, r -> c.categoryMenu = CategoryMenu(app, r) }, onUnlock = { actions.setProfileLocked(it, false) })
                        return@HorizontalPager
                    }
                    // Each page draws into its own layer, so sliding it only moves the layer.
                    Box(Modifier.fillMaxSize().graphicsLayer().padding(top = safeTop + metrics.gridTopBelowSafeArea)) {
                        // Pixel's date, over the first page (S-065).
                        if (index == 0 && LocalOrchardTheme.current.glance) {
                            Glance(metrics, Modifier.offset(y = -metrics.gridTopBelowSafeArea).height(metrics.gridTopBelowSafeArea).padding(start = metrics.sideMargin))
                        }
                        shown.page(index).forEach { item ->
                            if (item.key in hidden || !c.drawable(item.key, shown)) return@forEach
                            key(item.key) {
                                val cell = item.place as Place.Cell
                                val target = with(density) {
                                    IntOffset(
                                        (metrics.iconLeft(cell.x) - (metrics.columnPitch - metrics.iconSize) / 2).roundToPx(),
                                        metrics.iconTop(cell.y).roundToPx(),
                                    )
                                }
                                // Other items slide aside with a spring as the dragged one moves.
                                val position by animateIntOffsetAsState(target, LocalOrchardTheme.current.motion.itemMove.spec(), label = "cell")
                                Item(item.key, showLabel = showLabels, Modifier.offset { position })
                            }
                        }
                    }
                }
                HomePill(
                    c, editing, look, metrics,
                    Modifier.align(Alignment.BottomCenter).padding(bottom = metrics.pillBottom).graphicsLayer { alpha = 1f - libraryShare() },
                )
                // The dock stays still while the pages slide.
                Platter(
                    surface = Surface.Dock,
                    wallpaper = wallpaper,
                    wallpaperX = wallpaperX,
                    frosted = frostedGlass,
                    dark = dark,
                    shape = LocalOrchardTheme.current.shapes.dock,
                    blur = metrics.clearGlass,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = metrics.dockSideInset, end = metrics.dockSideInset, bottom = metrics.dockBottomInset)
                        .fillMaxWidth()
                        .height(metrics.dockHeight)
                        .graphicsLayer { alpha = 1f - libraryShare() },
                )
                // Pixel's search bar, under the dock (S-065).
                if (metrics.searchBarHeight.value > 0f) {
                    HomeSearchBar(
                        look, metrics, onClick = { if (!editing) c.spotlight = true },
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(start = metrics.sideMargin, end = metrics.sideMargin, bottom = metrics.searchBarBottom),
                    )
                }
                // The dock fades away on the App Library, and its icons stop answering there: they stay composed but
                // unplaced, so coming back doesn't build them again.
                val dock = shown.dock
                dock.forEach { item ->
                    if (item.key in hidden || !c.drawable(item.key, shown)) return@forEach
                    key(item.key) {
                        val target = geometry.dockIcon((item.place as Place.Dock).slot, dock.size) - Offset(columnInset, 0f)
                        val position by animateIntOffsetAsState(target.round(), LocalOrchardTheme.current.motion.itemMove.spec(), label = "dock")
                        Item(item.key, showLabel = false, Modifier.placedUnless { onLibrary }.offset { position }.graphicsLayer { alpha = 1f - libraryShare() })
                    }
                }

                if (editing) EditModeButtons(c, look, metrics, onDone = actions.finishEditing)

                FlyingIcons(c, look, metrics, largeIcons, columnInset)

              }
                FolderPanel(c, look, metrics, safeTop)
                LibraryGroupPanel(c, look, metrics, safeTop)
                LibrarySearch(c, look, metrics, safeTop)
                AppsScreen(c, apps, profiles, layout.hidden, look, metrics, safeTop)
                SpotlightSearch(c, look, metrics, safeTop, launches)
                EditPages(c, look, metrics, safeTop)
                TodayView(c, look, metrics, safeTop)
                WidgetGallery(c, look, metrics, safeTop)
                HomeOverlays(c, look, metrics, safeTop)
                CustomizeSheet(c, iconStyle, look, metrics)
                IconPicker(c, look, metrics)
                EditStackSheet(c, look, metrics)
            }
        }
    }
}

/**
 * The pill, which turns into the page dots while the pages move (and in edit mode). Its own composable, so the
 * page and scroll changes it reads recompose it alone, not the whole Home Screen.
 */
@Composable
private fun HomePill(c: HomeController, editing: Boolean, look: GlassLook, metrics: HomeMetrics, modifier: Modifier) {
    val pager = c.pager
    val scope = rememberCoroutineScope()
    var showDots by remember { mutableStateOf(false) }
    LaunchedEffect(pager) {
        snapshotFlow { pager.isScrollInProgress }.collectLatest { moving ->
            if (moving) showDots = true else { delay(DOTS_LINGER_MS); showDots = false }
        }
    }
    PagePill(
        pageCount = c.pageCount,
        currentPage = pager.currentPage,
        position = { pager.currentPage + pager.currentPageOffsetFraction },
        // In edit mode the page dots replace the pill, as on iOS; One UI has only the dots.
        showDots = showDots || editing || LocalOrchardTheme.current.pageIndicator != PageIndicator.SearchPill,
        onPage = { scope.launch { pager.animateScrollToPage(it) } },
        onSearch = { if (!editing) c.spotlight = true },
        wallpaper = look.wallpaper,
        wallpaperX = look.wallpaperX,
        frosted = look.frosted,
        dark = look.dark,
        metrics = metrics,
        // Pixel's dots show only while the pages move, and in edit mode.
        modifier = if (LocalOrchardTheme.current.pageIndicator == PageIndicator.DotsWhileMoving) {
            val shown by animateFloatAsState(if (showDots || editing) 1f else 0f, LocalOrchardTheme.current.motion.pillMorph.spec(), label = "dotsShown")
            modifier.graphicsLayer { alpha = shown }
        } else modifier,
    )
}

/** Lays the content out but doesn't place it while [hidden] says so: not drawn, not touched, still composed. */
private fun Modifier.placedUnless(hidden: () -> Boolean): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) { if (!hidden()) placeable.place(0, 0) }
}

private const val DOTS_LINGER_MS = 900L
/** How long after an app's launch Orchard still in front means it didn't open. */
private const val LAUNCH_SETTLE_MS = 700L
private const val EDGE_HOLD_MS = 600L
/** How long a dragged app must hover over another to make a folder, as on iOS. */
private const val MERGE_HOLD_MS = 400L
/** How long a dragged item must rest before the others move aside. */
private const val REORDER_HOLD_MS = 220L
