package io.github.matguitarist.orchard.data

/**
 * A Home page's cells across and down (Settings › Home Screen Grid). 4 by 6, as on iOS, unless the owner
 * picks another. The layout keeps its grid: its cells mean nothing without it.
 */
enum class Grid(val id: String, val columns: Int, val rows: Int) {
    // 4 × 5 is the Pixel's own grid (S-065).
    FourByFive("4x5", 4, 5), FourBySix("4x6", 4, 6), FourBySeven("4x7", 4, 7), FiveBySix("5x6", 5, 6), FiveBySeven("5x7", 5, 7);

    val cells: Int get() = columns * rows

    fun index(cell: Place.Cell) = cell.y * columns + cell.x
    fun cellAt(page: Int, index: Int) = Place.Cell(page, index % columns, index / columns)
    /** Cell [index] counted across every page. */
    fun cellAt(index: Int) = Place.Cell(index / cells, index % columns, (index % cells) / columns)

    companion object {
        val Default = FourBySix
        fun fromId(id: String?): Grid = entries.firstOrNull { it.id == id } ?: Default
    }
}

/** The default grid's size, for the tests and anything that doesn't know the layout. */
const val COLUMNS = 4
const val ROWS = 6
const val CELLS_PER_PAGE = COLUMNS * ROWS
