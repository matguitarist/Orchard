package io.github.matguitarist.orchard.data

/** A Home page holds 4 columns by 6 rows, as on iOS. */
const val COLUMNS = 4
const val ROWS = 6
const val CELLS_PER_PAGE = COLUMNS * ROWS

/** Splits items into pages of [perPage], keeping their order. An empty list still has one page. */
fun <T> paginate(items: List<T>, perPage: Int = CELLS_PER_PAGE): List<List<T>> {
    require(perPage > 0)
    if (items.isEmpty()) return listOf(emptyList())
    return items.chunked(perPage)
}
