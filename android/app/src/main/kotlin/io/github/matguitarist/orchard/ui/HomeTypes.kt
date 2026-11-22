package io.github.matguitarist.orchard.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.orchard.data.FolderKey
import io.github.matguitarist.orchard.data.ItemKey
import io.github.matguitarist.orchard.data.Place
import io.github.matguitarist.orchard.data.WidgetKey
import io.github.matguitarist.orchard.data.WidgetSize

// The small pieces of state HomeController hands to the composables: drags, menus, folders.

/** A widget being resized by its handle (S-022): the sizes it can take, and the one the finger is at. */
class Resizing(val key: WidgetKey, val sizes: List<WidgetSize>, val start: WidgetSize, val startWidth: Float, val startHeight: Float) {
    var size by mutableStateOf(start)
}

/** The App Library's category menu (S-017): the app long-pressed, and its icon's bounds in window pixels. */
class CategoryMenu(val app: AppEntry, val anchor: Rect)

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
    /** Apps tapped with another finger while this one is held: they ride along, in that order (S-057). */
    val extras = mutableStateListOf<Joining>()
    val extraKeys: List<AppKey> get() = extras.map { it.key }
}

/** An app joining a drag (S-057): it flies from where its icon was, [from], into the stack under the finger. */
class Joining(val key: AppKey, val from: Offset) {
    val progress = Animatable(0f)
}

/** A dropped item flying to its place. */
class Settling(val key: ItemKey, val position: Animatable<Offset, AnimationVector2D>)

/** An open folder (S-013), and where its icon was when it opened. */
class OpenFolder(val key: FolderKey, val iconTopLeft: Offset)
