package io.github.matguitarist.orchard.ui

import android.app.WallpaperManager
import android.graphics.RectF
import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import android.app.ActivityOptions
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.orchard.data.AppLibrary
import io.github.matguitarist.orchard.data.LaunchStats
import io.github.matguitarist.orchard.data.LibraryApp
import io.github.matguitarist.orchard.data.DOCK_SLOTS
import io.github.matguitarist.orchard.data.FolderKey
import io.github.matguitarist.orchard.data.HomeLayout
import io.github.matguitarist.orchard.data.ItemKey
import io.github.matguitarist.orchard.data.LayoutPlanner
import io.github.matguitarist.orchard.data.Place
import io.github.matguitarist.orchard.data.WallpaperScroll
import io.github.matguitarist.orchard.system.NotificationShade
import io.github.matguitarist.orchard.ui.theme.ContinuousRoundedShape
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import kotlinx.coroutines.delay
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
) {
    val dark = isSystemInDarkTheme()
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // "Remove animations" in Android's accessibility settings stops the jiggle.
    val reduceMotion = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }

    val c = remember { HomeController(scope, haptics) }
    // Kept current on every composition, like rememberUpdatedState: the gesture handler reads them later.
    c.layout = layout
    c.apps = apps
    c.shortcuts = shortcuts
    c.editing = editing
    c.actions = actions
    // The App Library is the page past the last one, out of reach in edit mode (S-015).
    val pager = rememberPagerState { c.pageCount + if (c.editing) 0 else 1 }
    c.pager = pager
    val libraryShare = remember(pager) { { (pager.currentPage + pager.currentPageOffsetFraction - (c.pageCount - 1)).coerceIn(0f, 1f) } }
    c.libraryShare = libraryShare
    val onLibrary by remember { derivedStateOf { !c.editing && libraryShare() > 0.98f } }
    val tiles = remember(apps, launches) {
        AppLibrary.tiles(apps.values.map { LibraryApp(it.key, it.category, it.installedAt) }, launches, System.currentTimeMillis())
    }

    // iOS keeps the wallpaper still while the pages slide. (Panning it is a later choice in Settings.)
    val wallpaperX = { WallpaperScroll.offset(0f, 1) }
    val look = GlassLook(wallpaper, wallpaperX, frostedGlass, dark)
    ReportWallpaperOffsets(pager, c.pageCount)
    LaunchedEffect(homePresses) {
        if (homePresses == 0) return@LaunchedEffect
        // Home closes an open folder first, as on iOS.
        when {
            c.pagesDraft != null -> c.closeEditPages()
            c.categoryMenu != null -> c.categoryMenu = null
            c.openFolder != null -> c.closeFolder()
            c.libraryGroup != null -> c.libraryGroup = null
            c.librarySearch -> c.librarySearch = false
            else -> pager.animateScrollToPage(0)
        }
    }

    var showDots by remember { mutableStateOf(false) }
    LaunchedEffect(pager.isScrollInProgress) {
        if (pager.isScrollInProgress) showDots = true else { delay(DOTS_LINGER_MS); showDots = false }
    }
    c.wobble = if (editing && !reduceMotion) {
        rememberInfiniteTransition(label = "jiggle").animateFloat(
            0f, 1f, infiniteRepeatable(tween(JIGGLE_MS, easing = LinearEasing)), label = "jiggle",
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

    // The others move aside once the finger rests a moment: every move restarts the wait.
    val pending = drag?.pending
    val finger = drag?.finger
    LaunchedEffect(drag, pending, finger) {
        if (drag == null || pending == null) return@LaunchedEffect
        delay(REORDER_HOLD_MS)
        c.settleTarget(drag, pending)
    }

    val moves = rememberAccessibilityMoves(c)

    BoxWithConstraints(modifier) {
        val metrics = remember(maxWidth) { HomeMetrics(maxWidth.value) }
        val safeTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val geometry = remember(metrics, safeTop, constraints) {
            HomeGeometry(metrics, density, safeTop, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        }
        c.geometry = geometry
        val columnInset = with(density) { ((metrics.columnPitch - metrics.iconSize) / 2).toPx() }
        LaunchedEffect(pager.currentPage) { c.drag?.let(c::retarget) }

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
        fun Item(key: ItemKey, showLabel: Boolean, itemModifier: Modifier) = ItemIcon(c, key, look, metrics, showLabel, moves, itemModifier)

        Box(
            Modifier
                .fillMaxSize()
                .swipeDown(
                    enabled = { !c.editing && c.gestures.enabled && c.drag == null && libraryShare() == 0f },
                    onSwipeDown = { NotificationShade.expand(context) },
                )
                .homeGestures(c.gestures),
        ) {
          // Everything behind an open folder blurs and dims as it zooms open (S-013).
          val folderBlur = with(density) { metrics.glassBlur.toPx() } * 1.4f
          // An App Library tile opened blurs it the same way.
          val groupOpen by animateFloatAsState(if (c.libraryGroup != null || c.librarySearch || c.pagesDraft != null) 1f else 0f, tween(220), label = "group")
          Box(
              Modifier
                  .fillMaxSize()
                  .graphicsLayer {
                      val p = maxOf(c.folderZoom.value, groupOpen)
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
                userScrollEnabled = c.drag == null && c.categoryMenu == null && c.pagesDraft == null,
                flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = spring(dampingRatio = 1f, stiffness = 350f)),
                overscrollEffect = remember { RubberBandOverscroll() },
            ) { index ->
                if (index >= c.pageCount) {
                    AppLibraryPage(tiles, apps, look, metrics, safeTop, onOpen = actions.open, onExpand = { c.libraryGroup = it }, onSearch = { c.librarySearch = true }, onLongPress = { app, r -> c.categoryMenu = CategoryMenu(app, r) })
                    return@HorizontalPager
                }
                // Each page draws into its own layer, so sliding it only moves the layer.
                Box(Modifier.fillMaxSize().graphicsLayer().padding(top = safeTop + metrics.gridTopBelowSafeArea)) {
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
                            val position by animateIntOffsetAsState(target, spring(stiffness = Spring.StiffnessMediumLow), label = "cell")
                            Item(item.key, showLabel = true, Modifier.offset { position })
                        }
                    }
                }
            }
            PagePill(
                pageCount = c.pageCount,
                currentPage = pager.currentPage,
                position = { pager.currentPage + pager.currentPageOffsetFraction },
                // In edit mode the page dots replace the pill, as on iOS.
                showDots = showDots || editing,
                onPage = { scope.launch { pager.animateScrollToPage(it) } },
                wallpaper = wallpaper,
                wallpaperX = wallpaperX,
                frosted = frostedGlass,
                dark = dark,
                metrics = metrics,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = metrics.pillBottom)
                    .graphicsLayer { alpha = 1f - libraryShare() },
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
                    .height(metrics.dockHeight)
                    .graphicsLayer { alpha = 1f - libraryShare() },
            )
            // The dock fades away on the App Library, and its icons stop answering there.
            val dock = if (onLibrary) emptyList() else shown.dock
            dock.forEach { item ->
                if (item.key in hidden || !c.drawable(item.key, shown)) return@forEach
                key(item.key) {
                    val target = geometry.dockIcon((item.place as Place.Dock).slot, dock.size) - Offset(columnInset, 0f)
                    val position by animateIntOffsetAsState(target.round(), spring(stiffness = Spring.StiffnessMediumLow), label = "dock")
                    Item(item.key, showLabel = false, Modifier.offset { position }.graphicsLayer { alpha = 1f - libraryShare() })
                }
            }

            if (editing) {
                val top = safeTop + 4.dp - (48.dp - metrics.topButtonHeight) / 2
                GlassCapsuleButton(
                    stringResource(R.string.edit), look, metrics, onClick = { c.editMenu = true },
                    modifier = Modifier.align(Alignment.TopStart).padding(start = metrics.topButtonLeft).offset(y = top),
                )
                GlassCapsuleButton(
                    stringResource(R.string.done), look, metrics, onClick = actions.finishEditing, bold = true,
                    modifier = Modifier.align(Alignment.TopEnd).padding(end = metrics.topButtonRight).offset(y = top),
                )
            }

            // The item being dragged, or flying to where it was dropped: a little larger, without its label.
            c.drag?.let { d ->
                ItemIcon(
                    c, d.key, look, metrics, showLabel = false, moves = null,
                    modifier = Modifier
                        .offset { (d.finger - d.grab - Offset(columnInset, 0f)).round() }
                        .graphicsLayer { scaleX = 1.1f; scaleY = 1.1f },
                )
            }
            c.settling?.let { s ->
                ItemIcon(
                    c, s.key, look, metrics, showLabel = false, moves = null,
                    modifier = Modifier.offset { (s.position.value - Offset(columnInset, 0f)).round() },
                )
            }

          }
            FolderPanel(c, look, metrics, safeTop)
            LibraryGroupPanel(c, look, metrics, safeTop)
            LibrarySearch(c, look, metrics, safeTop)
            EditPages(c, look, metrics, safeTop)
            HomeOverlays(c, look, metrics, safeTop)
        }
    }
}

/**
 * One item where it sits: an app or a folder. [moves] null draws it inert, for the drag layer.
 */
@Composable
private fun ItemIcon(
    c: HomeController,
    key: ItemKey,
    look: GlassLook,
    metrics: HomeMetrics,
    showLabel: Boolean,
    moves: ((ItemKey) -> List<CustomAccessibilityAction>)?,
    modifier: Modifier,
) {
    val live = moves != null
    val highlighted = c.drag?.let { it.armed && it.hover == key } == true
    when (key) {
        is AppKey -> {
            val app = c.apps[key] ?: return
            AppIcon(
                app, metrics,
                onOpen = if (c.editing || !live) null else c.actions.open,
                showLabel = showLabel,
                modifier = modifier,
                jiggle = if (live) c.jiggleOf(key) else null,
                onRemove = if (c.editing && live) ({ c.removing = app }) else null,
                actions = moves?.invoke(key).orEmpty(),
                highlighted = highlighted,
            )
        }
        is ShortcutKey -> {
            val shortcut = c.shortcuts[key] ?: return
            val view = LocalView.current
            HomeIcon(
                label = shortcut.label,
                description = shortcut.label,
                metrics = metrics,
                onClick = if (c.editing || !live) null else ({ bounds ->
                    val options = ActivityOptions.makeScaleUpAnimation(view, bounds.left, bounds.top, bounds.width(), bounds.height())
                    c.actions.openShortcut(shortcut, bounds, options.toBundle())
                }),
                showLabel = showLabel,
                modifier = modifier,
                jiggle = if (live) c.jiggleOf(key) else null,
                // A shortcut goes without asking, as a bookmark does on iOS: nothing is uninstalled.
                onRemove = if (c.editing && live) ({ c.actions.removeShortcut(key) }) else null,
                removeLabel = stringResource(R.string.remove_badge, shortcut.label),
                actions = moves?.invoke(key).orEmpty(),
                highlighted = highlighted,
            ) { imageModifier ->
                val icon = shortcut.icon
                if (icon != null) Image(icon, contentDescription = null, modifier = imageModifier)
                else Box(imageModifier.background(Color.White))
            }
        }
        is FolderKey -> {
            val folder = c.shown.folders[key] ?: c.layout.folders[key] ?: return
            FolderIcon(
                folder, c.apps, look, metrics,
                onOpen = if (live) ({ _ -> c.topLeftOf(key, c.shown)?.let { c.openFolder(key, it) } }) else null,
                showLabel = showLabel,
                modifier = modifier,
                jiggle = if (live) c.jiggleOf(key) else null,
                actions = moves?.invoke(key).orEmpty(),
                highlighted = highlighted,
            )
        }
    }
}

/** TalkBack's move actions in edit mode: to the dock, to each other page, to a new page. */
@Composable
private fun rememberAccessibilityMoves(c: HomeController): (ItemKey) -> List<CustomAccessibilityAction> {
    val context = LocalContext.current
    val moveToDock = stringResource(R.string.move_to_dock)
    val moveToNewPage = stringResource(R.string.move_to_new_page)
    return { key ->
        val layout = c.layout
        val item = layout.items.firstOrNull { it.key == key }
        if (!c.editing || item == null) emptyList() else buildList {
            if (item.place !is Place.Dock && layout.dock.size < DOCK_SLOTS) {
                add(CustomAccessibilityAction(moveToDock) { c.actions.move(key, Place.Dock(layout.dock.size)) })
            }
            for (page in 0 until layout.pageCount) {
                if ((item.place as? Place.Cell)?.page == page) continue
                add(CustomAccessibilityAction(context.getString(R.string.move_to_page, page + 1)) {
                    c.actions.move(key, LayoutPlanner.firstFreeCell(layout, page))
                })
            }
            add(CustomAccessibilityAction(moveToNewPage) { c.actions.move(key, Place.Cell(layout.pageCount, 0, 0)) })
        }
    }
}

/** Tells Android the page steps; the wallpaper itself stays centered, as on iOS. */
@Composable
private fun ReportWallpaperOffsets(pager: PagerState, pageCount: Int) {
    val view = LocalView.current
    val context = LocalContext.current
    LaunchedEffect(pageCount) {
        val manager = WallpaperManager.getInstance(context)
        manager.setWallpaperOffsetSteps(WallpaperScroll.step(pageCount), 1f)
        view.windowToken?.let { manager.setWallpaperOffsets(it, 0.5f, 0.5f) }
    }
}

private const val DOTS_LINGER_MS = 900L
private const val EDGE_HOLD_MS = 600L
/** How long a dragged app must hover over another to make a folder, as on iOS. */
private const val MERGE_HOLD_MS = 400L
/** How long a dragged item must rest before the others move aside. */
private const val REORDER_HOLD_MS = 220L
private const val JIGGLE_MS = 560
