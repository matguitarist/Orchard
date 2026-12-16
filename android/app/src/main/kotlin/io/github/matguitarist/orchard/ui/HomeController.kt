package io.github.matguitarist.orchard.ui

import io.github.matguitarist.orchard.ui.theme.ThemeMotion
import android.graphics.Rect
import io.github.matguitarist.orchard.data.WidgetKey
import io.github.matguitarist.orchard.data.WidgetSize
import android.os.Bundle
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.orchard.data.FolderKey
import io.github.matguitarist.orchard.data.HomeLayout
import io.github.matguitarist.orchard.data.ItemKey
import io.github.matguitarist.orchard.data.LayoutPlanner
import io.github.matguitarist.orchard.data.LibraryTile
import io.github.matguitarist.orchard.data.Place
import io.github.matguitarist.orchard.data.ShortcutEntry
import io.github.matguitarist.orchard.data.ShortcutKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * The Home Screen's state while it's showing: what's being dragged, which menu or folder is open, and the
 * gesture rules (S-007, S-012). The composables draw it; the model saves what it decides.
 */
@Stable
class HomeController(private val scope: CoroutineScope, private val haptics: HapticFeedback) {
    var layout by mutableStateOf(HomeLayout.Empty)
    var apps by mutableStateOf<Map<AppKey, AppEntry>>(emptyMap())
    var shortcuts by mutableStateOf<Map<ShortcutKey, ShortcutEntry>>(emptyMap())
    var editing by mutableStateOf(false)
    lateinit var actions: HomeActions
    lateinit var pager: PagerState
    lateinit var geometry: HomeGeometry
    /** Called as an app opens: the wallpaper zooms with it (S-040). */
    var onLaunch: () -> Unit = {}

    /** Opens an app from any icon, prompting for biometrics first when the app is locked. */
    fun open(app: AppEntry, bounds: Rect, options: Bundle) {
        if (app.key in layout.locked) {
            actions.unlockApp(app) {
                onLaunch()
                actions.open(app, bounds, options)
            }
        } else {
            onLaunch()
            actions.open(app, bounds, options)
        }
    }

    /** Remove animations is on (S-039): folders fade in place instead of zooming. */
    var reduceMotion = false
    /** The jiggle's phase, 0 to 1, while edit mode is on and animations are allowed. */
    var wobble: State<Float>? = null

    var drag by mutableStateOf<DragState?>(null)
    var settling by mutableStateOf<Settling?>(null)
    /** The apps that rode along with a dropped one, flying to their places (S-057). */
    var landing by mutableStateOf<List<Settling>>(emptyList())
    var extraPage by mutableStateOf(false)
    var iconMenu by mutableStateOf<IconHit?>(null)
    var editMenu by mutableStateOf(false)
    var removing by mutableStateOf<AppEntry?>(null)
    var openFolder by mutableStateOf<OpenFolder?>(null)
        private set
    /** An App Library tile opened to show all its apps (S-015). */
    var libraryGroup by mutableStateOf<LibraryTile?>(null)
    /** The App Library's search list is open (S-016). */
    var librarySearch by mutableStateOf(false)
    /** Search from any page (S-049). */
    var spotlight by mutableStateOf(false)
    /** One UI's Apps screen (S-063). */
    var appsOpen by mutableStateOf(false)
    /** The Today View left of the first page (S-050), and whether the gallery adds to it. */
    /** How the Home Screen moves: the theme's, set as the screen composes (S-059). */
    var motion: ThemeMotion = ThemeMotion.Ios
    val today = TodayReveal(scope) { motion }
    var galleryForToday by mutableStateOf(false)
    /** The category menu of an app long-pressed in the App Library (S-017). */
    var categoryMenu by mutableStateOf<CategoryMenu?>(null)
    /** An app picked up in the App Library (S-058): the library slides away under it, to the last page. */
    var leavingLibrary by mutableStateOf(false)
        private set
    /** The widget whose remove alert is open (S-023). */
    var removingWidget by mutableStateOf<WidgetKey?>(null)
    /** The widget stack open in the Edit Stack sheet. */
    var editingStack by mutableStateOf<WidgetKey?>(null)
    /** A widget's handle, held (S-022). */
    var resizing by mutableStateOf<Resizing?>(null)
    /** The widget gallery, open (S-021). */
    var widgetGallery by mutableStateOf(false)
    /** The Customize sheet is open (M4); the screen sets it from the model. */
    var customizing by mutableStateOf(false)
    /** The app whose icon Edit Icon is changing (S-031). */
    var editingIcon by mutableStateOf<AppEntry?>(null)
    /** Edit Pages, open (S-020). */
    var pagesDraft by mutableStateOf<PagesDraft?>(null)
    /** How far the App Library has slid in: 0 on the Home pages, 1 on it. Set by the screen. */
    var libraryShare: () -> Float = { 0f }
    /** The open folder's zoom, 0 (its icon) to 1 (the panel): the panel and the blur behind it follow it (S-013). */
    val folderZoom = Animatable(0f)
    private var folderJob: Job? = null
    /** An app dragged out of the open folder: the panel fades but stays until the finger lifts. */
    var folderHandedOff by mutableStateOf(false)
        private set

    /** A panel over the pages (a Search, an App Library group, Edit Pages, the gallery): the pages blur behind it. */
    val panelOpen: Boolean get() = libraryGroup != null || librarySearch || spotlight || appsOpen || pagesDraft != null || widgetGallery

    /** Something on top takes the touches, so the Home Screen's own gestures wait. */
    val overlayOpen: Boolean get() = panelOpen || iconMenu != null || editMenu || removing != null || removingWidget != null ||
        openFolder != null || today.isOpen || categoryMenu != null || customizing || editingIcon != null || editingStack != null

    /** The pages hold still while an item is dragged, or a menu or panel needs them where they are. */
    val pagerLocked: Boolean get() = drag != null || categoryMenu != null || pagesDraft != null || widgetGallery

    /** The widget gallery (S-021), adding to the page showing or, with [forToday], to the Today View (S-050). */
    fun openWidgetGallery(forToday: Boolean = false) {
        editMenu = false
        galleryForToday = forToday
        widgetGallery = true
    }

    fun closeWidgetGallery() {
        widgetGallery = false
        galleryForToday = false
    }

    /** The Home button closes what's on top first, as on iOS. False when nothing was open. */
    fun closeTopmost(): Boolean {
        when {
            removing != null -> removing = null
            removingWidget != null -> removingWidget = null
            iconMenu != null -> iconMenu = null
            editMenu -> editMenu = false
            editingIcon != null -> editingIcon = null
            editingStack != null -> editingStack = null
            widgetGallery -> closeWidgetGallery()
            pagesDraft != null -> closeEditPages()
            categoryMenu != null -> categoryMenu = null
            openFolder != null -> closeFolder()
            libraryGroup != null -> libraryGroup = null
            librarySearch -> librarySearch = false
            spotlight -> spotlight = false
            appsOpen -> appsOpen = false
            today.isOpen -> today.close()
            else -> return false
        }
        return true
    }

    /** Edit Pages (S-020), from the edit menu. */
    fun openEditPages() {
        editMenu = false
        pagesDraft = PagesDraft(layout)
    }

    /** Applies Edit Pages and goes back to edit mode. */
    fun closeEditPages() {
        val draft = pagesDraft ?: return
        pagesDraft = null
        actions.arrangePages(draft.order.toList(), draft.shown)
    }

    /** Opens a folder from its icon (S-013). */
    fun openFolder(key: FolderKey, iconTopLeft: Offset) {
        iconMenu = null
        folderHandedOff = false
        openFolder = OpenFolder(key, iconTopLeft)
        folderJob?.cancel()
        folderJob = scope.launch {
            folderZoom.snapTo(0f)
            if (reduceMotion) withContext(Motion.Unscaled) { folderZoom.animateTo(1f, motion.fade.spec()) }
            else folderZoom.animateTo(1f, motion.folderOpen.spec())
        }
    }

    /** Closes the open folder, shrinking it back into its icon. */
    fun closeFolder() {
        val open = openFolder ?: return
        folderJob?.cancel()
        folderJob = scope.launch {
            if (reduceMotion) withContext(Motion.Unscaled) { folderZoom.animateTo(0f, motion.fade.spec()) }
            else folderZoom.animateTo(0f, motion.folderClose.spec())
            if (openFolder === open) openFolder = null
        }
    }

    /** An app dragged past the panel's edge carries on over the Home Screen (S-013). */
    fun handOffFromFolder(app: AppKey, grab: Offset, finger: Offset) {
        folderHandedOff = true
        folderJob?.cancel()
        folderJob = scope.launch { folderZoom.animateTo(0f, motion.folderClose.spec()) }
        startDrag(app, grab, finger)
    }

    /**
     * The finger moved on after a long press opened an app's category menu in the App Library (S-058): the menu
     * closes, edit mode starts, and the app rides under the finger to the last page, to land like any other.
     * [touched] is where the finger came down on the library's smaller icon.
     */
    fun pickUpFromLibrary(menu: CategoryMenu, touched: Offset, finger: Offset) {
        categoryMenu = null
        // From an opened tile or the search list too: they close as the app lifts.
        libraryGroup = null
        librarySearch = false
        // From One UI's Apps screen, the app lands on the page under it (S-063).
        val fromApps = appsOpen
        appsOpen = false
        val app = menu.app.key
        if (!drawable(app)) return
        val a = menu.anchor
        val scale = if (a.width > 0f) geometry.icon / a.width else 1f
        if (fromApps) {
            startDrag(app, (touched - a.topLeft) * scale, finger)
            return
        }
        leavingLibrary = true
        startDrag(app, (touched - a.topLeft) * scale, finger)
        scope.launch {
            try {
                pager.animateScrollToPage(layout.pageCount - 1)
            } finally {
                leavingLibrary = false
                drag?.let(::retarget)
            }
        }
    }

    /** The finger lifted after a hand-off: the drop lands, and the folder is gone. */
    fun finishHandOff() {
        drop()
        folderHandedOff = false
        openFolder = null
    }

    /** While dragging, the pages show where everything would go if the item were dropped here. */
    val shown: HomeLayout by derivedStateOf {
        val r = resizing
        val d = drag
        val t = d?.target
        when {
            r != null -> LayoutPlanner.resizeWidget(layout, r.key, r.size) ?: layout
            d == null || t == null -> layout
            d.extras.isNotEmpty() -> LayoutPlanner.moveGroup(layout, d.key, d.extraKeys, t) ?: layout
            else -> LayoutPlanner.move(layout, d.key, t) ?: layout
        }
    }

    /** The widget sizes [key] can take, for TalkBack's resize actions and the handle. */
    fun sizesOf(key: WidgetKey): List<WidgetSize> {
        val widget = layout.widgets[key] ?: return emptyList()
        // A stack keeps its size: its widgets may not share another.
        if (widget.stack.isNotEmpty()) return listOf(widget.size)
        widget.builtIn?.let { return it.sizes }
        val g = geometry
        return actions.widgetSizes(widget.appWidgetId, g.columnPitch, g.rowPitch).ifEmpty { listOf(widget.size) }
    }

    /** The finger moved a resize handle by [moved] since it touched it: the nearest size wins. */
    fun resizeBy(moved: Offset) {
        val r = resizing ?: return
        val g = geometry
        val width = r.startWidth + moved.x
        val height = r.startHeight + moved.y
        val best = r.sizes.minBy { abs(g.widgetWidth(it.columns) - width) + abs(g.widgetHeight(it.rows) - height) }
        if (best != r.size) {
            r.size = best
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }

    val pageCount: Int get() = shown.pageCount + if (extraPage && drag != null && shown.pageCount == layout.pageCount) 1 else 0

    /** Items drawn by the drag layer instead of in their place. */
    val hidden: Set<ItemKey> get() = setOfNotNull(drag?.key, settling?.key) + drag?.extraKeys.orEmpty() + landing.map { it.key }

    /** Whether [key] can be drawn: an app that's installed and readable, or a folder that exists. */
    fun drawable(key: ItemKey, l: HomeLayout = layout) = when (key) {
        is AppKey -> key in apps
        is FolderKey -> key in l.folders
        is ShortcutKey -> key in shortcuts
        is WidgetKey -> key in l.widgets
    }

    fun jiggleOf(key: ItemKey): (() -> Float)? = wobble?.let { w ->
        val phase = (key.hashCode() and 0xff) / 255f
        { sin((w.value + phase) * 2 * PI).toFloat() * JIGGLE_DEGREES }
    }

    /** An item's icon top-left on screen. A page's icons count only on the page showing, and only at rest if [atRest]. */
    fun topLeftOf(key: ItemKey, l: HomeLayout = layout, atRest: Boolean = false): Offset? = when (val place = l.placeOf(key)) {
        is Place.Dock -> geometry.dockIcon(place.slot, l.dock.size)
        is Place.Cell -> if (place.page == pager.currentPage && (!atRest || pager.currentPageOffsetFraction == 0f)) {
            geometry.cellIcon(place.x, place.y)
        } else null
        null -> null
    }

    /** Where to shrink an app's window when swiping home (S-009): its icon, or its folder's. */
    fun iconOf(app: AppKey): Offset? {
        if (app !in apps) return null
        return topLeftOf(layout.folderOf(app) ?: app, atRest = true)
    }

    /** Where a dragged item would land: a folder in the making when held over an item's middle, else a cell or a dock slot. */
    fun retarget(d: DragState) {
        val g = geometry
        val center = d.finger - d.grab + Offset(g.icon / 2, g.icon / 2)
        val carried = setOf(d.key) + d.extraKeys
        val over = if (d.key is AppKey) itemUnder(center, shown, exclude = carried, MERGE_REACH) else null
        if (over != null) {
            // Nothing moves aside while the app hovers over another (S-012).
            d.hover = over
            d.pending = null
            return
        }
        // A widget held over another of its size stacks on it (S-027).
        val onto = (d.key as? WidgetKey)?.let { widgetUnder(d.finger - d.grab, it) }
        if (onto != null) {
            d.hover = onto
            d.pending = null
            return
        }
        d.hover = null
        // Near an item but not on its middle: maybe on the way there, so nothing moves yet.
        if (d.key !is WidgetKey && itemUnder(center, shown, exclude = carried, NEUTRAL_REACH) != null) {
            d.pending = null
            return
        }
        val dock = layout.dock
        val next = if (g.overDock(center) && d.key !is WidgetKey) {
            val staying = dock.count { it.key !in carried }
            Place.Dock(g.dockSlotNear(center.x, staying + 1))
        } else {
            val (x, y) = g.cellNear(center)
            // Still sliding away from the App Library: the last page is where it's heading.
            Place.Cell(if (leavingLibrary) minOf(pager.currentPage, layout.pageCount - 1) else pager.currentPage, x, y)
        }
        d.pending = next.takeIf { it != d.target }
    }

    /** The finger rested on [d]'s pending place: the others move aside now. */
    fun settleTarget(d: DragState, place: Place) {
        if (d.pending == place) {
            d.target = place
            d.pending = null
        }
    }

    /** A widget of [key]'s size whose top-left is near [topLeft], on this page (S-027). */
    private fun widgetUnder(topLeft: Offset, key: WidgetKey): WidgetKey? {
        val l = layout
        val size = l.widgets[key]?.size ?: return null
        val reach = geometry.icon * MERGE_REACH * 2
        return l.page(pager.currentPage).firstNotNullOfOrNull { item ->
            val other = item.key as? WidgetKey ?: return@firstNotNullOfOrNull null
            val cell = item.place as Place.Cell
            other.takeIf { it != key && l.widgets[it]?.size == size && (geometry.cellIcon(cell.x, cell.y) - topLeft).getDistance() < reach }
        }
    }

    /** True over a stack of widgets on this page, outside edit mode: its own vertical swipe flips it (S-027). */
    fun stackAt(point: Offset): Boolean {
        if (editing || pager.currentPageOffsetFraction != 0f) return false
        val l = layout
        return l.page(pager.currentPage).any { item ->
            val key = item.key as? WidgetKey ?: return@any false
            val widget = l.widgets[key] ?: return@any false
            val cell = item.place as Place.Cell
            widget.stack.isNotEmpty() && geometry.itemRect(geometry.cellIcon(cell.x, cell.y), widget.size.columns, widget.size.rows).contains(point)
        }
    }

    private fun itemUnder(center: Offset, l: HomeLayout, exclude: Set<ItemKey>, within: Float): ItemKey? {
        val g = geometry
        val reach = g.icon * within
        fun near(topLeft: Offset) = (topLeft + Offset(g.icon / 2, g.icon / 2) - center).getDistance() < reach
        if (g.overDock(center)) {
            return l.dock.firstOrNull { it.key !in exclude && drawable(it.key, l) && near(g.dockIcon((it.place as Place.Dock).slot, l.dock.size)) }?.key
        }
        return l.page(pager.currentPage).firstOrNull {
            val cell = it.place as Place.Cell
            it.key !is WidgetKey && it.key !in exclude && drawable(it.key, l) && near(g.cellIcon(cell.x, cell.y))
        }?.key
    }

    fun startDrag(key: ItemKey, grab: Offset, finger: Offset) {
        iconMenu = null
        if (!editing) actions.startEditing()
        if (!drawable(key)) return
        settling = null
        val d = DragState(key, grab, finger)
        d.target = layout.placeOf(key)
        drag = d
        retarget(d)
    }

    fun dragTo(finger: Offset) {
        val d = drag ?: return
        d.finger = finger
        retarget(d)
    }

    fun drop() {
        val d = drag ?: return
        val before = layout
        val hover = d.hover
        drag = null
        extraPage = false
        if (d.armed && hover is WidgetKey && d.key is WidgetKey) {
            val dest = topLeftOf(hover, before)
            if (actions.stackWidget(d.key, hover)) {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                dest?.let { fly(d, it, accepted = true) }
                return
            }
        }
        val extras = d.extraKeys
        if (d.armed && hover != null && d.key is AppKey) {
            val dest = topLeftOf(hover, before)
            val merged = if (extras.isEmpty()) actions.merge(d.key, hover) else actions.mergeGroup(listOf(d.key) + extras, hover)
            if (merged) {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                // The apps sink into the folder.
                dest?.let { fly(d, it, accepted = true) }
                land(d, before) { dest }
                return
            }
        }
        // Lifted before resting: it lands where the finger is.
        val target = d.pending ?: d.target
        val accepted = target != null && if (extras.isEmpty()) actions.move(d.key, target) else actions.moveGroup(d.key, extras, target)
        val after = when {
            !accepted -> before
            extras.isEmpty() -> LayoutPlanner.move(before, d.key, target) ?: before
            else -> LayoutPlanner.moveGroup(before, d.key, extras, target) ?: before
        }
        if (!accepted && target is Place.Dock) haptics.performHapticFeedback(HapticFeedbackType.Reject)
        // The icon flies to its cell; a refused drop springs back with a bounce.
        topLeftOf(d.key, after)?.let { fly(d, it, accepted) }
        land(d, before) { topLeftOf(it, after) }
    }

    /** Where the [index]th app riding along sits under the dragged one: a little down and to the right (S-057). */
    fun stackSpot(d: DragState, index: Int): Offset = d.finger - d.grab + Offset(1f, 1f) * (geometry.icon * STACK_STEP * (index + 1))

    /**
     * Another finger tapped [point] while an app is held (S-057): the app there joins it, as on iOS. Only apps
     * ride along, and only with an app.
     */
    fun join(point: Offset) {
        val d = drag ?: return
        if (d.key !is AppKey || d.hover != null) return
        val carried = setOf(d.key) + d.extraKeys
        val app = hitAt(point, shown, exclude = carried)?.let { hit -> (hit.key as? AppKey)?.let { it to hit.topLeft } } ?: return
        val joining = Joining(app.first, app.second)
        d.extras += joining
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        scope.launch { joining.progress.animateTo(1f, motion.flightJoin.spec()) }
        retarget(d)
    }

    /** The apps that rode along fly from the stack to [destOf] their places, or back where they were if it has none. */
    private fun land(d: DragState, before: HomeLayout, destOf: (AppKey) -> Offset?) {
        val flights = d.extras.mapIndexedNotNull { i, j ->
            val dest = destOf(j.key) ?: topLeftOf(j.key, before) ?: return@mapIndexedNotNull null
            Settling(j.key, Animatable(stackSpot(d, i), Offset.VectorConverter)) to dest
        }
        if (flights.isEmpty()) return
        landing = flights.map { it.first }
        flights.forEach { (flight, dest) ->
            scope.launch {
                flight.position.animateTo(dest, motion.flightLand.spec())
                landing = landing - flight
            }
        }
    }

    /** The item drawn under [point] in [l], or null over the wallpaper; [exclude] are being carried. */
    private fun hitAt(point: Offset, l: HomeLayout, exclude: Set<ItemKey> = emptySet()): IconHit? {
        l.dock.forEach { item ->
            val topLeft = geometry.dockIcon((item.place as Place.Dock).slot, l.dock.size)
            if (item.key !in exclude && drawable(item.key, l) && geometry.iconRect(topLeft).contains(point)) return IconHit(item.key, topLeft)
        }
        if (pager.currentPageOffsetFraction != 0f) return null
        l.page(pager.currentPage).forEach { item ->
            val cell = item.place as Place.Cell
            val topLeft = geometry.cellIcon(cell.x, cell.y)
            val (columns, rows) = l.spanOf(item.key)
            if (item.key !in exclude && drawable(item.key, l) && geometry.itemRect(topLeft, columns, rows).contains(point)) return IconHit(item.key, topLeft)
        }
        return null
    }

    private fun fly(d: DragState, dest: Offset, accepted: Boolean) {
        val flight = Settling(d.key, Animatable(d.finger - d.grab, Offset.VectorConverter))
        settling = flight
        scope.launch {
            flight.position.animateTo(dest, (if (accepted) motion.flightLand else motion.flightReject).spec())
            if (settling === flight) settling = null
        }
    }

    /** The Home Screen's own gestures (HomeGestures), answered with this state. */
    val gestures = object : HomeGestureHandler {
        override val enabled get() = !overlayOpen && libraryShare() < 0.02f
        override val editing get() = this@HomeController.editing
        override fun iconAt(point: Offset): IconHit? = hitAt(point, layout)
        override fun isControl(point: Offset): Boolean {
            if (!this@HomeController.editing) return false
            if (geometry.inChrome(point)) return true
            val l = layout
            return l.dock.any { it.key !is FolderKey && geometry.nearBadge(point, geometry.dockIcon((it.place as Place.Dock).slot, l.dock.size)) } ||
                l.page(pager.currentPage).any { item ->
                    val cell = item.place as Place.Cell
                    val (columns, rows) = l.spanOf(item.key)
                    item.key is WidgetKey && geometry.nearWidgetBadge(point, geometry.itemRect(geometry.cellIcon(cell.x, cell.y), columns, rows))
                } ||
                l.page(pager.currentPage).any { it.key !is FolderKey && it.key !is WidgetKey && (it.place as Place.Cell).let { c -> geometry.nearBadge(point, geometry.cellIcon(c.x, c.y)) } }
        }
        override fun onLongPress(hit: IconHit) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            iconMenu = hit
        }
        override fun onLongPressWallpaper() {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            actions.startEditing()
        }
        override fun onHeld() {
            iconMenu = null
            actions.startEditing()
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        override fun onDragStart(hit: IconHit, touched: Offset, finger: Offset) = startDrag(hit.key, touched - hit.topLeft, finger)
        override fun onDrag(finger: Offset) = dragTo(finger)
        override fun onDragEnd() = drop()
        override fun onTapWhileDragging(point: Offset) = join(point)
        override fun onTapWallpaper() = actions.finishEditing()
        // Between the top bar and the page dots: a double tap on the Search pill or the dock isn't one.
        override fun onDoubleTapWallpaper(point: Offset) {
            if (point.y > geometry.gridTop && point.y < geometry.pillTop) actions.lockScreen()
        }
        override fun resizeHandleAt(point: Offset): Boolean {
            if (!this@HomeController.editing || pager.currentPageOffsetFraction != 0f) return false
            val l = layout
            val item = l.page(pager.currentPage).firstOrNull { item ->
                val key = item.key as? WidgetKey ?: return@firstOrNull false
                val cell = item.place as Place.Cell
                val (columns, rows) = l.spanOf(key)
                geometry.nearHandle(point, geometry.itemRect(geometry.cellIcon(cell.x, cell.y), columns, rows))
            } ?: return false
            val key = item.key as WidgetKey
            val widget = l.widgets[key] ?: return false
            resizing = Resizing(key, sizesOf(key), widget.size, geometry.widgetWidth(widget.size.columns), geometry.widgetHeight(widget.size.rows))
            return true
        }
        override fun onResize(moved: Offset) = resizeBy(moved)
        override fun onResizeEnd() {
            val r = resizing ?: return
            resizing = null
            if (r.size != r.start && !actions.setWidgetSize(r.key, r.size)) haptics.performHapticFeedback(HapticFeedbackType.Reject)
        }
        override fun onTapIcon(hit: IconHit) {
            // Folders open in edit mode too, as on iOS; apps don't.
            (hit.key as? FolderKey)?.let { openFolder(it, hit.topLeft) }
        }
    }

    private companion object {
        /** One wobble every half second or so, a little over a degree each way. */
        const val JIGGLE_DEGREES = 1.2f
        /** How close to an item's middle a dragged app must be to make a folder, in icon sizes. */
        const val MERGE_REACH = 0.32f
        /** Closer than this, but not within [MERGE_REACH], the others stay put: the app may be heading for the middle. */
        const val NEUTRAL_REACH = 0.6f
        /** How far each app riding along sits from the one above it, in icon sizes (S-057). */
        const val STACK_STEP = 0.07f
    }
}
