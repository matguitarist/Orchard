package io.github.matguitarist.orchard.ui

import android.app.WallpaperManager
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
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
import io.github.matguitarist.orchard.data.DOCK_SLOTS
import io.github.matguitarist.orchard.data.HomeLayout
import io.github.matguitarist.orchard.data.LayoutPlanner
import io.github.matguitarist.orchard.data.Place
import io.github.matguitarist.orchard.data.WallpaperScroll
import io.github.matguitarist.orchard.system.NotificationShade
import io.github.matguitarist.orchard.ui.theme.ContinuousRoundedShape
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/** What the Home Screen can ask of the rest of the app. */
class HomeActions(
    val open: (AppEntry, Rect, Bundle) -> Unit,
    /** False when the drop is refused (a full dock). */
    val move: (AppKey, Place) -> Boolean,
    val startEditing: () -> Unit,
    val finishEditing: () -> Unit,
    /** The remove alert (S-008). */
    val removeFromHome: (AppKey) -> Unit,
    val uninstall: (AppEntry) -> Unit,
    /** The edit menu's Settings row (S-011); null greys it. */
    val openSettings: (() -> Unit)?,
)

/**
 * The Home pages, the pill and the dock, laid out with the iOS 27 measurements (docs/METRICS.md) scaled
 * to this screen. What sits where comes from the saved layout (S-003). Pages settle with a spring and
 * bounce at the ends (S-006). A long press opens an icon's menu; edit mode moves apps between cells,
 * pages and the dock (S-007).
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

    // Held as State objects too, so the gesture handler (made once) always reads the latest values.
    val dragState = remember { mutableStateOf<DragState?>(null) }
    var drag by dragState
    val settlingState = remember { mutableStateOf<Settling?>(null) }
    var settling by settlingState
    var extraPage by remember { mutableStateOf(false) }
    val iconMenuState = remember { mutableStateOf<IconHit?>(null) }
    var iconMenu by iconMenuState
    val editMenuState = remember { mutableStateOf(false) }
    var editMenu by editMenuState
    val removingState = remember { mutableStateOf<AppEntry?>(null) }
    var removing by removingState
    val layoutState = rememberUpdatedState(layout)
    val appsState = rememberUpdatedState(apps)
    val editingState = rememberUpdatedState(editing)
    val actionsState = rememberUpdatedState(actions)

    // While dragging, the pages show where everything would go if the app were dropped here.
    val dragKey = drag?.app?.key
    val dragTarget = drag?.target
    val shown = remember(layout, dragKey, dragTarget) {
        if (dragKey == null || dragTarget == null) layout else LayoutPlanner.move(layout, dragKey, dragTarget) ?: layout
    }
    val hidden = setOfNotNull(dragKey, settling?.app?.key)
    val pageCount = shown.pageCount + if (extraPage && drag != null && shown.pageCount == layout.pageCount) 1 else 0
    val pager = rememberPagerState { pageCount }

    // iOS keeps the wallpaper still while the pages slide. (Panning it is a later choice in Settings.)
    val wallpaperX = { WallpaperScroll.offset(0f, 1) }
    val look = GlassLook(wallpaper, wallpaperX, frostedGlass, dark)
    ReportWallpaperOffsets(pager, pageCount)
    LaunchedEffect(homePresses) { if (homePresses > 0) pager.animateScrollToPage(0) }

    var showDots by remember { mutableStateOf(false) }
    LaunchedEffect(pager.isScrollInProgress) {
        if (pager.isScrollInProgress) showDots = true else { delay(DOTS_LINGER_MS); showDots = false }
    }
    val wobble: State<Float>? = if (editing && !reduceMotion) {
        rememberInfiniteTransition(label = "jiggle").animateFloat(
            0f, 1f, infiniteRepeatable(tween(JIGGLE_MS, easing = LinearEasing)), label = "jiggle",
        )
    } else null
    fun jiggleOf(key: AppKey): (() -> Float)? = wobble?.let { w ->
        val phase = (key.hashCode() and 0xff) / 255f
        { sin((w.value + phase) * 2 * PI).toFloat() * JIGGLE_DEGREES }
    }

    val moveToDock = stringResource(R.string.move_to_dock)
    val moveToNewPage = stringResource(R.string.move_to_new_page)
    fun accessibilityMoves(key: AppKey): List<CustomAccessibilityAction> {
        if (!editing) return emptyList()
        val item = layout.items.firstOrNull { it.app == key } ?: return emptyList()
        val list = mutableListOf<CustomAccessibilityAction>()
        if (item.place !is Place.Dock && layout.dock.size < DOCK_SLOTS) {
            list += CustomAccessibilityAction(moveToDock) { actions.move(key, Place.Dock(layout.dock.size)) }
        }
        for (page in 0 until layout.pageCount) {
            if ((item.place as? Place.Cell)?.page == page) continue
            list += CustomAccessibilityAction(context.getString(R.string.move_to_page, page + 1)) {
                actions.move(key, LayoutPlanner.firstFreeCell(layout, page))
            }
        }
        list += CustomAccessibilityAction(moveToNewPage) { actions.move(key, Place.Cell(layout.pageCount, 0, 0)) }
        return list
    }

    BoxWithConstraints(modifier) {
        val metrics = remember(maxWidth) { HomeMetrics(maxWidth.value) }
        val safeTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val geometry = remember(metrics, safeTop, constraints) {
            HomeGeometry(metrics, density, safeTop, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        }
        val columnInset = with(density) { ((metrics.columnPitch - metrics.iconSize) / 2).toPx() }

        // Where a dragged app would land: the dock when its icon is over it, else the cell under it.
        fun retarget(d: DragState) {
            val center = d.finger - d.grab + Offset(geometry.icon / 2, geometry.icon / 2)
            val dock = layoutState.value.dock
            d.target = if (geometry.overDock(center)) {
                val fromDock = dock.any { it.app == d.app.key }
                Place.Dock(geometry.dockSlotNear(center.x, if (fromDock) dock.size else dock.size + 1))
            } else {
                val (x, y) = geometry.cellNear(center)
                Place.Cell(pager.currentPage, x, y)
            }
        }
        LaunchedEffect(pager.currentPage) { drag?.let(::retarget) }

        // Swipe home into the icon (S-009): the dock's icons always show; a page's only when it's the one showing.
        if (icons != null) {
            DisposableEffect(icons, geometry) {
                icons.find = find@{ app ->
                    val now = layoutState.value
                    if (app !in appsState.value) return@find null
                    val topLeft = when (val place = now.items.firstOrNull { it.app == app }?.place) {
                        is Place.Dock -> geometry.dockIcon(place.slot, now.dock.size)
                        is Place.Cell -> if (place.page == pager.currentPage && pager.currentPageOffsetFraction == 0f) geometry.cellIcon(place.x, place.y) else null
                        null -> null
                    } ?: return@find null
                    geometry.iconRect(topLeft).let { RectF(it.left, it.top, it.right, it.bottom) }
                }
                onDispose { icons.find = { null } }
            }
        }

        fun drop() {
            val d = drag ?: return
            val target = d.target
            val before = layoutState.value
            val accepted = target != null && actionsState.value.move(d.app.key, target)
            val after = if (accepted) LayoutPlanner.move(before, d.app.key, target!!) ?: before else before
            drag = null
            extraPage = false
            if (!accepted && target is Place.Dock) haptics.performHapticFeedback(HapticFeedbackType.Reject)
            val dest = when (val place = after.items.firstOrNull { it.app == d.app.key }?.place) {
                is Place.Cell -> if (place.page == pager.currentPage) geometry.cellIcon(place.x, place.y) else null
                is Place.Dock -> geometry.dockIcon(place.slot, after.dock.size)
                null -> null
            } ?: return
            // The icon flies to its cell; a refused drop springs back with a bounce.
            val flight = Settling(d.app, Animatable(d.finger - d.grab, Offset.VectorConverter))
            settling = flight
            scope.launch {
                flight.position.animateTo(dest, spring(dampingRatio = if (accepted) 0.85f else 0.45f, stiffness = 500f))
                if (settling === flight) settling = null
            }
        }

        // Hold a dragged icon at a side edge for 600 ms to turn the page, adding one past the last.
        val edge by remember {
            derivedStateOf {
                val d = drag ?: return@derivedStateOf 0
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
                    extraPage = true
                    snapshotFlow { pager.pageCount }.first { it > next }
                }
                // Its own job: moving off the edge mid-turn must not leave the pages half-way.
                scope.launch { pager.animateScrollToPage(next) }.join()
            }
        }

        val handler = remember(geometry) {
            object : HomeGestureHandler {
                override val enabled get() = iconMenuState.value == null && !editMenuState.value && removingState.value == null
                override val editing get() = editingState.value
                override fun iconAt(point: Offset): IconHit? {
                    val l = layoutState.value
                    val known = appsState.value
                    l.dock.forEach { item ->
                        val topLeft = geometry.dockIcon((item.place as Place.Dock).slot, l.dock.size)
                        if (item.app in known && geometry.iconRect(topLeft).contains(point)) return IconHit(item.app, topLeft)
                    }
                    if (pager.currentPageOffsetFraction != 0f) return null
                    l.page(pager.currentPage).forEach { item ->
                        val cell = item.place as Place.Cell
                        val topLeft = geometry.cellIcon(cell.x, cell.y)
                        if (item.app in known && geometry.iconRect(topLeft).contains(point)) return IconHit(item.app, topLeft)
                    }
                    return null
                }
                override fun isControl(point: Offset): Boolean {
                    if (!editingState.value) return false
                    if (geometry.inChrome(point)) return true
                    val l = layoutState.value
                    return l.dock.any { geometry.nearBadge(point, geometry.dockIcon((it.place as Place.Dock).slot, l.dock.size)) } ||
                        l.page(pager.currentPage).any { (it.place as Place.Cell).let { c -> geometry.nearBadge(point, geometry.cellIcon(c.x, c.y)) } }
                }
                override fun onLongPress(hit: IconHit) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    iconMenuState.value = hit
                }
                override fun onLongPressWallpaper() {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    actionsState.value.startEditing()
                }
                override fun onHeld() {
                    iconMenuState.value = null
                    actionsState.value.startEditing()
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                override fun onDragStart(hit: IconHit, touched: Offset, finger: Offset) {
                    iconMenuState.value = null
                    if (!editingState.value) actionsState.value.startEditing()
                    val app = appsState.value[hit.key] ?: return
                    settlingState.value = null
                    val d = DragState(app, grab = touched - hit.topLeft, finger = finger)
                    dragState.value = d
                    retarget(d)
                }
                override fun onDrag(finger: Offset) {
                    val d = dragState.value ?: return
                    d.finger = finger
                    retarget(d)
                }
                override fun onDragEnd() = drop()
                override fun onTapWallpaper() {
                    actionsState.value.finishEditing()
                }
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .swipeDown(
                    enabled = { !editingState.value && handler.enabled && dragState.value == null },
                    onSwipeDown = { NotificationShade.expand(context) },
                )
                .homeGestures(handler),
        ) {
            // Orchard's copy of the wallpaper; without it the system wallpaper shows through the window.
            wallpaper?.let { WallpaperCopy(it, wallpaperX, Modifier.fillMaxSize()) }
            HorizontalPager(
                pager,
                Modifier.fillMaxSize(),
                userScrollEnabled = drag == null,
                flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = spring(dampingRatio = 1f, stiffness = 350f)),
                overscrollEffect = remember { RubberBandOverscroll() },
            ) { index ->
                // Each page draws into its own layer, so sliding it only moves the layer.
                Box(Modifier.fillMaxSize().graphicsLayer().padding(top = safeTop + metrics.gridTopBelowSafeArea)) {
                    shown.page(index).forEach { item ->
                        val app = apps[item.app] ?: return@forEach
                        if (item.app in hidden) return@forEach
                        key(item.app) {
                            val cell = item.place as Place.Cell
                            val target = with(density) {
                                IntOffset(
                                    (metrics.iconLeft(cell.x) - (metrics.columnPitch - metrics.iconSize) / 2).roundToPx(),
                                    metrics.iconTop(cell.y).roundToPx(),
                                )
                            }
                            // Other apps slide aside with a spring as the dragged one moves.
                            val position by animateIntOffsetAsState(target, spring(stiffness = Spring.StiffnessMediumLow), label = "cell")
                            AppIcon(
                                app, metrics,
                                onOpen = if (editing) null else actions.open,
                                showLabel = true,
                                modifier = Modifier.offset { position },
                                jiggle = jiggleOf(item.app),
                                onRemove = if (editing) ({ removing = app }) else null,
                                actions = accessibilityMoves(item.app),
                            )
                        }
                    }
                }
            }
            PagePill(
                pageCount = pageCount,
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
            val dock = shown.dock
            dock.forEach { item ->
                val app = apps[item.app] ?: return@forEach
                if (item.app in hidden) return@forEach
                key(item.app) {
                    val target = geometry.dockIcon((item.place as Place.Dock).slot, dock.size) - Offset(columnInset, 0f)
                    val position by animateIntOffsetAsState(target.round(), spring(stiffness = Spring.StiffnessMediumLow), label = "dock")
                    AppIcon(
                        app, metrics,
                        onOpen = if (editing) null else actions.open,
                        showLabel = false,
                        modifier = Modifier.offset { position },
                        jiggle = jiggleOf(item.app),
                        onRemove = if (editing) ({ removing = app }) else null,
                        actions = accessibilityMoves(item.app),
                    )
                }
            }

            if (editing) {
                val top = safeTop + 4.dp - (48.dp - metrics.topButtonHeight) / 2
                GlassCapsuleButton(
                    stringResource(R.string.edit), look, metrics, onClick = { editMenu = true },
                    modifier = Modifier.align(Alignment.TopStart).padding(start = metrics.topButtonLeft).offset(y = top),
                )
                GlassCapsuleButton(
                    stringResource(R.string.done), look, metrics, onClick = actions.finishEditing, bold = true,
                    modifier = Modifier.align(Alignment.TopEnd).padding(end = metrics.topButtonRight).offset(y = top),
                )
            }

            // The app being dragged, or flying to where it was dropped: a little larger, without its label.
            drag?.let { d ->
                AppIcon(
                    d.app, metrics, onOpen = null, showLabel = false,
                    modifier = Modifier
                        .offset { (d.finger - d.grab - Offset(columnInset, 0f)).round() }
                        .graphicsLayer { scaleX = 1.1f; scaleY = 1.1f },
                )
            }
            settling?.let { s ->
                AppIcon(
                    s.app, metrics, onOpen = null, showLabel = false,
                    modifier = Modifier.offset { (s.position.value - Offset(columnInset, 0f)).round() },
                )
            }

            iconMenu?.let { hit ->
                Scrim { iconMenu = null }
                val rect = geometry.iconRect(hit.topLeft)
                val menuHeight = with(density) { (maxOf(metrics.menuRow, 48.dp) + 8.dp).toPx() }
                val below = rect.bottom + with(density) { 12.dp.toPx() }
                val y = if (below + menuHeight < geometry.dockTop) below else rect.top - menuHeight - with(density) { 12.dp.toPx() }
                val menuWidth = with(density) { metrics.menuWidth.toPx() }
                val margin = with(density) { 16.dp.toPx() }
                val x = rect.left.coerceIn(margin, geometry.width - menuWidth - margin)
                GlassMenu(
                    listOf(MenuRow(stringResource(R.string.edit_home_screen)) { iconMenu = null; actions.startEditing() }),
                    look, metrics,
                    Modifier.offset { IntOffset(x.toInt(), y.toInt()) },
                )
            }
            removing?.let { app ->
                // An alert waits for an answer: tapping outside it does nothing, as on iOS.
                Scrim { }
                RemoveAlert(
                    app, look, metrics,
                    onRemoveFromHome = { removing = null; actions.removeFromHome(app.key) },
                    onUninstall = { removing = null; actions.uninstall(app) },
                    onCancel = { removing = null },
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            if (editMenu) {
                Scrim { editMenu = false }
                GlassMenu(
                    listOf(
                        MenuRow(stringResource(R.string.add_widget), null),
                        MenuRow(stringResource(R.string.customize), null),
                        MenuRow(stringResource(R.string.edit_pages), null),
                        MenuRow(stringResource(R.string.settings), actions.openSettings?.let { open -> { editMenu = false; open() } }),
                    ),
                    look, metrics,
                    Modifier.align(Alignment.TopStart).padding(start = metrics.topButtonLeft, top = safeTop + 4.dp + metrics.topButtonHeight + 8.dp),
                )
            }
        }
    }
}

/** An app being dragged in edit mode: where the finger is, where on the icon it grabbed, and where it would land. */
class DragState(val app: AppEntry, val grab: Offset, finger: Offset) {
    var finger by mutableStateOf(finger)
    var target by mutableStateOf<Place?>(null)
}

/** A dropped app flying to its place. */
class Settling(val app: AppEntry, val position: Animatable<Offset, *>)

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
/** One wobble every half second or so, a little over a degree each way. */
private const val JIGGLE_MS = 560
private const val JIGGLE_DEGREES = 1.2f
