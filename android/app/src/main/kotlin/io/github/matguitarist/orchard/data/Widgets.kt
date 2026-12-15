package io.github.matguitarist.orchard.data

/** A widget on a Home page (S-021), by its number in layout.db. */
data class WidgetKey(val id: Long) : ItemKey

/** The iOS widget sizes, in Home cells (S-021). */
enum class WidgetSize(val id: String, val columns: Int, val rows: Int) {
    Small("s", 2, 2),
    Medium("m", 4, 2),
    Large("l", 4, 4),
    ExtraLarge("xl", 4, 6),
    ;

    companion object {
        fun fromId(id: String?): WidgetSize? = entries.firstOrNull { it.id == id }

        /** The smallest size that holds [columns] × [rows] cells; XL for anything bigger. */
        fun snap(columns: Int, rows: Int): WidgetSize =
            entries.firstOrNull { it.columns >= columns && it.rows >= rows } ?: ExtraLarge

        /**
         * The sizes a widget can take: the one its smallest span snaps to, and the larger ones it can grow
         * to, sideways when it resizes horizontally and down when it resizes vertically.
         */
        fun choices(minColumns: Int, minRows: Int, horizontal: Boolean, vertical: Boolean): List<WidgetSize> {
            val base = snap(minColumns, minRows)
            return entries.filter {
                it.columns >= base.columns && it.rows >= base.rows &&
                    (it.columns == base.columns || horizontal) && (it.rows == base.rows || vertical)
            }
        }

        /** How many cells of [pitch] a widget at least [length] long needs; lengths in the same unit. */
        fun cells(length: Float, pitch: Float): Int = kotlin.math.ceil(length / pitch - 0.05f).toInt().coerceAtLeast(1)
    }
}

/** Orchard's own widgets (S-025, S-026), drawn by Orchard itself: no app, no host id. */
enum class BuiltInWidget(val id: String, val sizes: List<WidgetSize>) {
    Clock("clock", listOf(WidgetSize.Small, WidgetSize.Medium, WidgetSize.Large)),
    Calendar("calendar", listOf(WidgetSize.Small, WidgetSize.Medium, WidgetSize.Large)),
    Battery("battery", listOf(WidgetSize.Small, WidgetSize.Medium)),
    Photos("photos", listOf(WidgetSize.Small, WidgetSize.Medium, WidgetSize.Large)),
    ;

    /** How layout.db and the gallery name its provider. */
    val provider: String get() = "orchard/$id"

    /** One on a page, at [size]. */
    fun widget(size: WidgetSize) = Widget(NO_ID, provider, 0, size, this)

    companion object {
        fun fromId(id: String?): BuiltInWidget? = entries.firstOrNull { it.id == id }

        /** The appWidgetId of a built-in widget: none. */
        const val NO_ID = -1
    }
}

/**
 * A widget on a page: an Android one by its id in Orchard's AppWidgetHost, its provider and profile, or one
 * of Orchard's own ([builtIn]); and its size.
 */
data class Widget(
    val appWidgetId: Int,
    val provider: String,
    val userSerial: Long,
    val size: WidgetSize,
    val builtIn: BuiltInWidget? = null,
    /** A stack (S-027): the widgets under this one, in order, all of its size. */
    val stack: List<Widget> = emptyList(),
    /** Which of [members] shows. */
    val shown: Int = 0,
    /** A stack turns by itself to the widget most likely wanted (S-048). */
    val smartRotate: Boolean = false,
) {
    /** Every widget in the stack, this one first; just this one when it isn't a stack. */
    val members: List<Widget> get() = listOf(copy(stack = emptyList(), shown = 0, smartRotate = false)) + stack

    /** The package of the app that gives this widget; Orchard's own have none. */
    val packageName: String? get() = if (builtIn != null) null else provider.substringBefore('/')

    /** The widget showing on top of the stack. */
    val front: Widget get() = members[shown.coerceIn(0, stack.size)]
}

/** What the layout needs of Orchard's AppWidgetHost: giving a bound id back. */
fun interface WidgetIds {
    fun delete(appWidgetId: Int)
}

object WidgetCleanup {
    /** The "–" on a widget (S-023): off its page, and its id deleted from the host so its app stops updating it. */
    fun remove(layout: HomeLayout, key: WidgetKey, ids: WidgetIds): HomeLayout {
        val widget = layout.widgets[key] ?: return layout
        widget.members.filter { it.builtIn == null }.forEach { ids.delete(it.appWidgetId) }
        return LayoutPlanner.removeWidget(layout, key)
    }

    /** Ids the host still holds that no widget on the pages uses: left by a crash mid-add, or a restored layout. */
    fun stale(hostIds: IntArray, layout: HomeLayout): List<Int> {
        val used = (layout.widgets.values.flatMap { it.members } + layout.today.orEmpty()).mapTo(HashSet()) { it.appWidgetId }
        return hostIds.filter { it !in used }
    }
}
