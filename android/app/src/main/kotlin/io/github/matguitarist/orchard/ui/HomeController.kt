package io.github.matguitarist.orchard.ui

import android.appwidget.AppWidgetHostView
import io.github.matguitarist.orchard.data.BuiltInWidget
import io.github.matguitarist.orchard.data.CalendarToday
import io.github.matguitarist.orchard.data.IconStyle
import io.github.matguitarist.orchard.system.IconPack
import io.github.matguitarist.orchard.data.IconChoice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Rect
import androidx.compose.ui.graphics.ImageBitmap
import io.github.matguitarist.orchard.data.WidgetKey
import io.github.matguitarist.orchard.data.WidgetSize
import io.github.matguitarist.orchard.system.WidgetApp
import io.github.matguitarist.orchard.system.WidgetChoice
import android.os.Bundle
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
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
import io.github.matguitarist.orchard.data.Category
import io.github.matguitarist.orchard.data.FolderKey
import io.github.matguitarist.orchard.data.HomeLayout
import io.github.matguitarist.orchard.data.ItemKey
import io.github.matguitarist.orchard.data.LayoutPlanner
import io.github.matguitarist.orchard.data.LibraryTile
import io.github.matguitarist.orchard.data.Place
import io.github.matguitarist.orchard.data.ShortcutEntry
import io.github.matguitarist.orchard.data.ShortcutKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** What the Home Screen can ask of the rest of the app. */
class HomeActions(
    val open: (AppEntry, Rect, Bundle) -> Unit,
    /** False when the drop is refused (a full dock). */
    val move: (ItemKey, Place) -> Boolean,
    /** Drops an app on an app or a folder (S-012). False when it can't. */
    val merge: (AppKey, ItemKey) -> Boolean,
    val reorderInFolder: (FolderKey, AppKey, Int) -> Unit,
    val renameFolder: (FolderKey, String) -> Unit,
    val startEditing: () -> Unit,
    val finishEditing: () -> Unit,
    /** The remove alert (S-008). */
    val removeFromHome: (AppKey) -> Unit,
    val uninstall: (AppEntry) -> Unit,
    /** The edit menu's Settings row (S-011); null greys it. */
    val openSettings: (() -> Unit)?,
    /** Hides an app (true) or shows it again (S-043). */
    val setHidden: (AppKey, Boolean) -> Unit = { _, _ -> },
    /** Pauses or turns on the work profile, locks or unlocks the private space (S-042). */
    val setProfileLocked: (io.github.matguitarist.orchard.data.Profile, Boolean) -> Unit = { _, _ -> },
    /** Files an app under another App Library category (S-017). */
    val chooseCategory: (AppEntry, Category) -> Unit = { _, _ -> },
    /** An app's shortcuts for its long-press menu (S-018); reads LauncherApps, so off the main thread. */
    val shortcutsOf: (AppEntry) -> List<ShortcutEntry> = { emptyList() },
    val openShortcut: (ShortcutEntry, Rect?, Bundle?) -> Unit = { _, _, _ -> },
    val removeShortcut: (ShortcutKey) -> Unit = {},
    /** Edit Pages (S-020): every page in its new order, and the ones to show. */
    val arrangePages: (List<Int>, Set<Int>) -> Unit = { _, _ -> },
    /** The widget gallery's apps for a cell pitch in pixels (S-021); slow, so off the main thread. */
    val widgetGallery: (Float, Float) -> List<WidgetApp> = { _, _ -> emptyList() },
    val widgetPreview: (AppWidgetProviderInfo) -> ImageBitmap? = { null },
    /** Binds a widget, runs its configure screen, then puts it on a page. */
    val addWidget: (WidgetChoice, WidgetSize, Int) -> Unit = { _, _, _ -> },
    val widgetView: (Context, Int) -> AppWidgetHostView? = { _, _ -> null },
    /** Tells a widget's view its size in dp. */
    val resizeWidget: (AppWidgetHostView, Float, Float) -> Unit = { _, _, _ -> },
    /** The sizes a widget can take (S-022), by its appWidgetId, for a cell pitch in pixels. */
    val widgetSizes: (Int, Float, Float) -> List<WidgetSize> = { _, _, _ -> emptyList() },
    val setSmartRotate: (WidgetKey, Boolean) -> Unit = { _, _ -> },
    /** The Today View's "–" and its reordering (S-050). */
    val removeFromToday: (Int) -> Unit = {},
    val moveInToday: (Int, Int) -> Unit = { _, _ -> },
    /** Asks for the contacts once, the first time a search could show them (S-049). */
    val askContacts: () -> Unit = {},
    /** Resizes a widget on its page; false when it would cover another widget. */
    val setWidgetSize: (WidgetKey, WidgetSize) -> Boolean = { _, _ -> false },
    /** The remove alert's Remove, for a widget (S-023). */
    val removeWidget: (WidgetKey) -> Unit = {},
    /** Today's events for the Calendar widget (S-026). */
    val calendar: StateFlow<CalendarToday> = MutableStateFlow(CalendarToday.NoAccess),
    /** A tap on one of Orchard's widgets: opens its app, or asks for calendar access. */
    val openBuiltIn: (BuiltInWidget) -> Unit = {},
    /** Drops a widget on one of its size (S-027); false when they can't stack. */
    val stackWidget: (WidgetKey, WidgetKey) -> Boolean = { _, _ -> false },
    /** A stack settled on another of its widgets. */
    val showInStack: (WidgetKey, Int) -> Unit = { _, _ -> },
    /** The menu's "Remove from Stack". */
    val unstack: (WidgetKey) -> Unit = {},
    /** Customize (M4). */
    val openCustomize: () -> Unit = {},
    val closeCustomize: () -> Unit = {},
    val setIconStyle: (IconStyle) -> Unit = {},
    /** The installed icon packs (S-030); reads the package manager, so off the main thread. */
    val iconPacks: () -> List<IconPack> = { emptyList() },
    /** Edit Icon (S-031): a pack's icons for an app, one icon small, the app's choice, and choosing. Off the main thread but the last. */
    val iconsIn: (pack: String, app: AppEntry) -> List<String> = { _, _ -> emptyList() },
    val iconPreview: (pack: String, name: String, px: Int) -> ImageBitmap? = { _, _, _ -> null },
    val iconChoiceOf: (AppEntry) -> IconChoice? = { null },
    val ownIcon: (AppEntry) -> ImageBitmap? = { null },
    val setAppIcon: (AppEntry, IconChoice?) -> Unit = { _, _ -> },
    /** Tinted's wallpaper color (S-033), off the main thread. */
    val wallpaperTint: () -> Int? = { null },
)

/** A widget being resized by its handle (S-022): the sizes it can take, and the one the finger is at. */
class Resizing(val key: WidgetKey, val sizes: List<WidgetSize>, val start: WidgetSize, val startWidth: Float, val startHeight: Float) {
    var size by mutableStateOf(start)
}

/** The App Library's category menu (S-017): the app long-pressed, and its icon's bounds in window pixels. */
class CategoryMenu(val app: AppEntry, val anchor: androidx.compose.ui.geometry.Rect)

/** An item under a finger, with its icon's top-left in window pixels. */
class IconHit(val key: ItemKey, val topLeft: Offset)

/** An item being dragged in edit mode: where the finger is, where on the icon it grabbed, and where it would land. */
class DragState(val key: ItemKey, val grab: Offset, finger: Offset) {
    var finger by mutableStateOf(finger)
    var target by mutableStateOf<Place?>(null)
    /** Where it would land once the finger rests a moment: the others move aside only then, as on iOS. */
    var pending by mutableStateOf<Place?>(null)
    /** The item under the dragged icon's middle (S-012). */
    var hover by mutableStateOf<ItemKey?>(null)
    /** Held over [hover] long enough: dropping now makes a folder, or adds to one. */
    var armed by mutableStateOf(false)
}

/** A dropped item flying to its place. */
class Settling(val key: ItemKey, val position: Animatable<Offset, AnimationVector2D>)

/** An open folder (S-013), and where its icon was when it opened. */
class OpenFolder(val key: FolderKey, val iconTopLeft: Offset)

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

    /** Opens an app from any icon. */
    fun open(app: AppEntry, bounds: Rect, options: Bundle) {
        onLaunch()
        actions.open(app, bounds, options)
    }

    /** Remove animations is on (S-039): folders fade in place instead of zooming. */
    var reduceMotion = false
    /** The jiggle's phase, 0 to 1, while edit mode is on and animations are allowed. */
    var wobble: State<Float>? = null

    var drag by mutableStateOf<DragState?>(null)
    var settling by mutableStateOf<Settling?>(null)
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
    /** The Today View left of the first page (S-050), and whether the gallery adds to it. */
    val today = TodayReveal(scope)
    var galleryForToday by mutableStateOf(false)
    /** The category menu of an app long-pressed in the App Library (S-017). */
    var categoryMenu by mutableStateOf<CategoryMenu?>(null)
    /** The widget whose remove alert is open (S-023). */
    var removingWidget by mutableStateOf<WidgetKey?>(null)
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
    /** An app dragged out of the open folder: the panel fades but stays until the finger lifts. */
    var folderHandedOff by mutableStateOf(false)
        private set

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
        scope.launch {
            folderZoom.snapTo(0f)
            if (reduceMotion) withContext(Motion.Unscaled) { folderZoom.animateTo(1f, Motion.fade) }
            else folderZoom.animateTo(1f, Motion.folderOpen)
        }
    }

    /** Closes the open folder, shrinking it back into its icon. */
    fun closeFolder() {
        val open = openFolder ?: return
        scope.launch {
            if (reduceMotion) withContext(Motion.Unscaled) { folderZoom.animateTo(0f, Motion.fade) }
            else folderZoom.animateTo(0f, Motion.folderClose)
            if (openFolder === open) openFolder = null
        }
    }

    /** An app dragged past the panel's edge carries on over the Home Screen (S-013). */
    fun handOffFromFolder(app: AppKey, grab: Offset, finger: Offset) {
        folderHandedOff = true
        scope.launch { folderZoom.animateTo(0f, Motion.folderClose) }
        startDrag(app, grab, finger)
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
    val hidden: Set<ItemKey> get() = setOfNotNull(drag?.key, settling?.key)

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
        val over = if (d.key is AppKey) itemUnder(center, shown, exclude = d.key, MERGE_REACH) else null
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
        if (d.key !is WidgetKey && itemUnder(center, shown, exclude = d.key, NEUTRAL_REACH) != null) {
            d.pending = null
            return
        }
        val dock = layout.dock
        val next = if (g.overDock(center) && d.key !is WidgetKey) {
            val fromDock = dock.any { it.key == d.key }
            Place.Dock(g.dockSlotNear(center.x, if (fromDock) dock.size else dock.size + 1))
        } else {
            val (x, y) = g.cellNear(center)
            Place.Cell(pager.currentPage, x, y)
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

    private fun itemUnder(center: Offset, l: HomeLayout, exclude: ItemKey, within: Float): ItemKey? {
        val g = geometry
        val reach = g.icon * within
        fun near(topLeft: Offset) = (topLeft + Offset(g.icon / 2, g.icon / 2) - center).getDistance() < reach
        if (g.overDock(center)) {
            return l.dock.firstOrNull { it.key != exclude && drawable(it.key, l) && near(g.dockIcon((it.place as Place.Dock).slot, l.dock.size)) }?.key
        }
        return l.page(pager.currentPage).firstOrNull {
            val cell = it.place as Place.Cell
            it.key !is WidgetKey && it.key != exclude && drawable(it.key, l) && near(g.cellIcon(cell.x, cell.y))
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
        if (d.armed && hover != null && d.key is AppKey) {
            val dest = topLeftOf(hover, before)
            if (actions.merge(d.key, hover)) {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                // The app sinks into the folder.
                dest?.let { fly(d, it, accepted = true) }
                return
            }
        }
        // Lifted before resting: it lands where the finger is.
        val target = d.pending ?: d.target
        val accepted = target != null && actions.move(d.key, target)
        val after = if (accepted) LayoutPlanner.move(before, d.key, target!!) ?: before else before
        if (!accepted && target is Place.Dock) haptics.performHapticFeedback(HapticFeedbackType.Reject)
        // The icon flies to its cell; a refused drop springs back with a bounce.
        topLeftOf(d.key, after)?.let { fly(d, it, accepted) }
    }

    private fun fly(d: DragState, dest: Offset, accepted: Boolean) {
        val flight = Settling(d.key, Animatable(d.finger - d.grab, Offset.VectorConverter))
        settling = flight
        scope.launch {
            flight.position.animateTo(dest, spring(dampingRatio = if (accepted) 0.85f else 0.45f, stiffness = 500f))
            if (settling === flight) settling = null
        }
    }

    /** The Home Screen's own gestures (HomeGestures), answered with this state. */
    val gestures = object : HomeGestureHandler {
        override val enabled get() = iconMenu == null && !editMenu && removing == null && removingWidget == null && openFolder == null &&
            libraryGroup == null && !librarySearch && !spotlight && !today.isOpen && categoryMenu == null && pagesDraft == null && !widgetGallery && !customizing && editingIcon == null && libraryShare() < 0.02f
        override val editing get() = this@HomeController.editing
        override fun iconAt(point: Offset): IconHit? {
            val l = layout
            l.dock.forEach { item ->
                val topLeft = geometry.dockIcon((item.place as Place.Dock).slot, l.dock.size)
                if (drawable(item.key) && geometry.iconRect(topLeft).contains(point)) return IconHit(item.key, topLeft)
            }
            if (pager.currentPageOffsetFraction != 0f) return null
            l.page(pager.currentPage).forEach { item ->
                val cell = item.place as Place.Cell
                val topLeft = geometry.cellIcon(cell.x, cell.y)
                val (columns, rows) = l.spanOf(item.key)
                if (drawable(item.key) && geometry.itemRect(topLeft, columns, rows).contains(point)) return IconHit(item.key, topLeft)
            }
            return null
        }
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
        override fun onTapWallpaper() = actions.finishEditing()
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
    }
}
