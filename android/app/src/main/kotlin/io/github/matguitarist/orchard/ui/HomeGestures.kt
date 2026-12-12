package io.github.matguitarist.orchard.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput

/** What a gesture on the Home Screen does; the screen decides with what it knows (S-007). */
interface HomeGestureHandler {
    /** Off while a menu is open: its scrim takes the taps. */
    val enabled: Boolean
    val editing: Boolean
    /** The icon under [point], with its top-left, or null over the wallpaper. */
    fun iconAt(point: Offset): IconHit?
    /** Buttons, badges, the pill: their own clickables handle them. */
    fun isControl(point: Offset): Boolean
    fun onLongPress(hit: IconHit)
    /** A long press on the wallpaper goes straight to edit mode, as on iOS 27. */
    fun onLongPressWallpaper()
    /** Still holding after the menu showed: edit mode starts, as on iOS. */
    fun onHeld()
    /** [touched] is where the finger first came down: where on the icon it holds it. */
    fun onDragStart(hit: IconHit, touched: Offset, finger: Offset)
    fun onDrag(finger: Offset)
    fun onDragEnd()
    /** Another finger tapped [point] while an icon is dragged: the app there joins it (S-057). */
    fun onTapWhileDragging(point: Offset) = Unit
    fun onTapWallpaper()
    /** Outside edit mode, two quick taps on the wallpaper at [point]: lock the phone. */
    fun onDoubleTapWallpaper(point: Offset) = Unit
    /** A tap on an item in edit mode, where the item itself doesn't get it. */
    fun onTapIcon(hit: IconHit)
    /** In edit mode, a widget's resize handle under [point] (S-022): true starts resizing it. */
    fun resizeHandleAt(point: Offset): Boolean = false
    /** The finger moved [moved] from where it touched the handle. */
    fun onResize(moved: Offset) = Unit
    fun onResizeEnd() = Unit
}

/**
 * The Home Screen's own gestures, seen before the pager and the icons (Initial pass):
 * - outside edit mode: a long press on an icon opens its menu; holding on starts edit mode; moving then drags
 * - in edit mode: touching an icon and moving drags it; tapping the wallpaper ends edit mode
 * Taps on icons, and swipes that don't start on a dragged icon, go on to the icons and the pager.
 */
fun Modifier.homeGestures(handler: HomeGestureHandler): Modifier = pointerInput(handler) {
    val slop = viewConfiguration.touchSlop
    val doubleTap = viewConfiguration.doubleTapTimeoutMillis
    // The last tap on the wallpaper, for a double tap: when it lifted and where it touched.
    var lastUp = Long.MIN_VALUE / 2
    var lastAt = Offset.Zero
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (!handler.enabled || handler.isControl(down.position)) return@awaitEachGesture
        val hit = handler.iconAt(down.position)
        val id = down.id

        if (handler.editing && handler.resizeHandleAt(down.position)) {
            down.consume()
            try {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == id } ?: break
                    change.consume()
                    if (!change.pressed) break
                    handler.onResize(change.position - down.position)
                }
            } finally {
                handler.onResizeEnd()
            }
            return@awaitEachGesture
        }
        if (handler.editing) {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == id } ?: return@awaitEachGesture
                if (!change.pressed) {
                    if (hit == null) handler.onTapWallpaper() else { change.consume(); handler.onTapIcon(hit) }
                    return@awaitEachGesture
                }
                if ((change.position - down.position).getDistance() > slop) {
                    if (hit == null) return@awaitEachGesture // a page swipe
                    change.consume()
                    dragIcon(handler, hit, id, down.position, change.position, slop)
                    return@awaitEachGesture
                }
                if (hit != null) change.consume()
            }
        }

        if (hit == null) {
            val lift = withTimeoutOrNull(LONG_PRESS_MS) { liftTime(id, down.position, slop) }
            if (lift != null) {
                if (lift < 0) return@awaitEachGesture // moved: a swipe
                if (down.uptimeMillis - lastUp <= doubleTap && (down.position - lastAt).getDistance() <= slop * DOUBLE_TAP_REACH) {
                    lastUp = Long.MIN_VALUE / 2
                    handler.onDoubleTapWallpaper(down.position)
                } else {
                    lastUp = lift
                    lastAt = down.position
                }
                return@awaitEachGesture
            }
            handler.onLongPressWallpaper()
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == id } ?: return@awaitEachGesture
                change.consume()
                if (!change.pressed) return@awaitEachGesture
            }
        }
        // Lifted or moved before the long press: a tap for the icon, or a swipe for the pager.
        if (withTimeoutOrNull(LONG_PRESS_MS) { liftedOrMoved(id, down.position, slop) } != null) return@awaitEachGesture
        handler.onLongPress(hit)
        var held = false
        while (true) {
            val event = if (held) awaitPointerEvent(PointerEventPass.Initial)
            else withTimeoutOrNull(HOLD_TO_EDIT_MS - LONG_PRESS_MS) { awaitPointerEvent(PointerEventPass.Initial) }
            if (event == null) {
                held = true
                handler.onHeld()
                continue
            }
            val change = event.changes.firstOrNull { it.id == id } ?: return@awaitEachGesture
            change.consume() // so the icon doesn't also open the app
            if (!change.pressed) return@awaitEachGesture
            if ((change.position - down.position).getDistance() > slop) {
                dragIcon(handler, hit, id, down.position, change.position, slop)
                return@awaitEachGesture
            }
        }
    }
}

/**
 * An app held in the App Library (S-058): the long press opens its category menu as before ([held] is that menu
 * once it shows), and moving the finger past slop then picks the app up and carries it to the pages, as on iOS.
 * Seen before the library's icons (Initial pass); nothing is consumed until the app is picked up.
 */
fun Modifier.libraryDrag(
    onLibrary: () -> Boolean,
    held: () -> CategoryMenu?,
    onPickUp: (menu: CategoryMenu, touched: Offset, finger: Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
): Modifier = pointerInput(Unit) {
    val slop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (!onLibrary() || held() != null) return@awaitEachGesture
        val id = down.id
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == id } ?: return@awaitEachGesture
            if (!change.pressed) return@awaitEachGesture
            // The menu opened during this touch, so it's this finger's app.
            val menu = held() ?: continue
            if ((change.position - down.position).getDistance() <= slop) continue
            change.consume()
            onPickUp(menu, down.position, change.position)
            break
        }
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
                val change = event.changes.firstOrNull { it.id == id } ?: break
                if (!change.pressed) break
                onDrag(change.position)
            }
        } finally {
            onDragEnd()
        }
    }
}

/**
 * A long press on an icon whose own clickable has none (an App Library tile's panel): [onLongPress] runs with the
 * icon's bounds, and the rest of the touch is eaten so the icon doesn't open. [libraryDrag], an ancestor, still
 * sees the moves first and can pick the app up.
 */
fun Modifier.longPressIcon(bounds: () -> androidx.compose.ui.geometry.Rect?, onLongPress: (androidx.compose.ui.geometry.Rect) -> Unit): Modifier = pointerInput(Unit) {
    val slop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (withTimeoutOrNull(LONG_PRESS_MS) { liftedOrMoved(down.id, down.position, slop) } != null) return@awaitEachGesture
        val r = bounds() ?: return@awaitEachGesture
        onLongPress(r)
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
            change.consume()
            if (!change.pressed) return@awaitEachGesture
        }
    }
}

/**
 * A swipe up or down anywhere on a page (S-010, S-049): when the first move past slop is mostly vertical,
 * [onSwipe] runs with whether it went up, and the rest of the gesture is eaten, so the pager and the icons
 * never see it. Horizontal moves, taps and long presses pass through untouched, and so does a swipe up that
 * [takesUp] refuses, so Android's own swipe up from the bottom (home, recent apps) isn't caught early.
 */
fun Modifier.verticalSwipe(enabled: (Offset) -> Boolean, takesUp: (Offset) -> Boolean, onSwipe: (up: Boolean) -> Unit, key: Any? = Unit): Modifier = pointerInput(key) {
    val slop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (!enabled(down.position)) return@awaitEachGesture
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
            if (!change.pressed || change.isConsumed) return@awaitEachGesture
            val move = change.position - down.position
            if (move.getDistance() <= slop) continue
            // Held first, it's a drag of what's under the finger (an icon, out of its menu), not a swipe.
            if (change.uptimeMillis - down.uptimeMillis > SWIPE_MAX_HOLD_MS) return@awaitEachGesture
            if (kotlin.math.abs(move.y) < 2 * kotlin.math.abs(move.x)) return@awaitEachGesture
            if (move.y < 0f && !takesUp(down.position)) return@awaitEachGesture
            change.consume()
            onSwipe(move.y < 0f)
            while (true) {
                val rest = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                rest.consume()
                if (!rest.pressed) return@awaitEachGesture
            }
        }
    }
}

private suspend fun AwaitPointerEventScope.liftedOrMoved(id: PointerId, start: Offset, slop: Float): Boolean {
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == id } ?: return true
        if (!change.pressed || (change.position - start).getDistance() > slop) return true
    }
}

/** When the finger lifted without moving past [slop], or −1 when it moved or went away. */
private suspend fun AwaitPointerEventScope.liftTime(id: PointerId, start: Offset, slop: Float): Long {
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == id } ?: return -1
        if ((change.position - start).getDistance() > slop) return -1
        if (!change.pressed) return change.uptimeMillis
    }
}

/** Drags [hit] with finger [id]; a quick tap of another finger on the way is handed over, for S-057. */
private suspend fun AwaitPointerEventScope.dragIcon(handler: HomeGestureHandler, hit: IconHit, id: PointerId, touched: Offset, at: Offset, slop: Float) {
    handler.onDragStart(hit, touched, at)
    val others = HashMap<PointerId, Offset>()
    try {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            for (other in event.changes) {
                if (other.id == id) continue
                // Eaten, so the pages and the icons never see the second finger.
                other.consume()
                when {
                    other.pressed && !other.previousPressed -> others[other.id] = other.position
                    other.pressed -> others[other.id]?.let { if ((other.position - it).getDistance() > slop) others.remove(other.id) }
                    else -> others.remove(other.id)?.let(handler::onTapWhileDragging)
                }
            }
            val change = event.changes.firstOrNull { it.id == id } ?: break
            change.consume()
            if (!change.pressed) break
            handler.onDrag(change.position)
        }
    } finally {
        handler.onDragEnd()
    }
}

/** iOS opens an icon's menu after about half a second, and edit mode if the finger stays a second. */
private const val LONG_PRESS_MS = 450L
private const val HOLD_TO_EDIT_MS = 1100L
/** A swipe starts moving within this; later, the finger was holding something. */
private const val SWIPE_MAX_HOLD_MS = 300L
/** How far apart, in touch slops, the two taps of a double tap may land. */
private const val DOUBLE_TAP_REACH = 6
