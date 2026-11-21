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

/** An Android widget on a page: its id in Orchard's AppWidgetHost, its provider and profile, its size. */
data class Widget(val appWidgetId: Int, val provider: String, val userSerial: Long, val size: WidgetSize)
