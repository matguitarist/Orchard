package io.github.matguitarist.orchard.data

/**
 * Page-level operations: regridding (S-053), compacting empty pages, Edit Pages ordering (S-020),
 * and scoping changes to shown pages. Called through [LayoutPlanner].
 */
internal object GridPlanner {
    /**
     * Settings › Home Screen Grid: lays every page out again on [grid]. Widgets go first, each as near its
     * old top-left as fits; then every icon whose cell still exists and is free stays where it was, gaps
     * included; then the others take the free cells after the icon before them, in reading order. What no
     * longer fits goes on a page of its own right after. Hidden pages stay hidden, after the shown ones.
     */
    fun regrid(layout: HomeLayout, grid: Grid): HomeLayout {
        if (layout.grid == grid) return layout
        val cells = layout.items.filter { it.place is Place.Cell }
        var out = layout.copy(grid = grid, items = layout.items - cells.toSet(), pageCount = 0, hiddenPages = 0)
        var shownEnd = 0
        for (page in 0 until layout.allPages) {
            val start = out.pageCount
            val here = cells.filter { (it.place as Place.Cell).page == page }
                .sortedWith(compareBy({ (it.place as Place.Cell).y }, { (it.place as Place.Cell).x }))
            for (w in here.filter { it.key is WidgetKey }) {
                val key = w.key as WidgetKey
                val cell = w.place as Place.Cell
                val l = out
                out = WidgetPlanner.placeWidget(l, key, start, Place.Cell(start, cell.x, cell.y))
                    ?: (start..l.pageCount).firstNotNullOf { WidgetPlanner.placeWidget(l, key, it, null) }
            }
            val icons = here.filter { it.key !is WidgetKey }
            val blocked = WidgetPlanner.covered(out, start).toMutableSet()
            out.items.filter { it.key !is WidgetKey && (it.place as? Place.Cell)?.page == start }.mapTo(blocked) { grid.index(it.place as Place.Cell) }
            val stays = icons.filter { val c = it.place as Place.Cell; c.x < grid.columns && c.y < grid.rows && grid.index(c) !in blocked }
            stays.forEach { blocked += grid.index(it.place as Place.Cell) }
            out = out.copy(
                pageCount = maxOf(out.pageCount, if (stays.isEmpty()) out.pageCount else start + 1),
                items = out.items + stays.map { HomeItem(it.key, (it.place as Place.Cell).copy(page = start)) },
            )
            val overflow = mutableListOf<ItemKey>()
            var after = -1 // the cell of the icon before, in reading order
            for (item in icons) {
                if (item in stays) { after = grid.index(item.place as Place.Cell); continue }
                val free = ((after + 1 until grid.cells) + (0..after)).firstOrNull { it !in blocked }
                if (free == null) { overflow += item.key; continue }
                blocked += free
                after = free
                out = out.copy(pageCount = maxOf(out.pageCount, start + 1), items = out.items + HomeItem(item.key, grid.cellAt(start, free)))
            }
            for (key in overflow) out = appendIcon(out, key, start + 1)
            if (page == layout.pageCount - 1) shownEnd = out.pageCount
        }
        val shown = maxOf(1, shownEnd)
        return out.copy(pageCount = shown, hiddenPages = (out.pageCount - shown).coerceAtLeast(0))
    }

    /** Puts a one-cell item in the first free cell from page [from] on, adding a page when they're full. */
    private fun appendIcon(layout: HomeLayout, key: ItemKey, from: Int): HomeLayout {
        val g = layout.grid
        var page = from
        while (true) {
            val taken = LayoutPlanner.singles(layout.items, page).mapTo(HashSet()) { g.index(it.place as Place.Cell) }
            val free = LayoutPlanner.freeCells(layout, page).firstOrNull { it !in taken }
            if (free != null) return layout.copy(pageCount = maxOf(layout.pageCount, page + 1), items = layout.items + HomeItem(key, g.cellAt(page, free)))
            page++
        }
    }

    /**
     * Removes pages with nothing on them, shown or hidden, keeping at least one shown page: on reconcile, and
     * when edit mode ends.
     */
    fun compact(layout: HomeLayout): HomeLayout {
        val used = layout.items.mapNotNull { (it.place as? Place.Cell)?.page }.toSortedSet()
        val shown = used.filter { it < layout.pageCount }
        val hidden = used.filter { it >= layout.pageCount }
        if (shown.size == layout.pageCount && hidden.size == layout.hiddenPages && hidden.all { it < layout.allPages }) return layout
        val shownCount = maxOf(1, shown.size)
        val renumber = shown.withIndex().associate { (new, old) -> old to new } +
            hidden.withIndex().associate { (new, old) -> old to shownCount + new }
        return layout.copy(pageCount = shownCount, hiddenPages = hidden.size, items = renumbered(layout.items, renumber))
    }

    /**
     * Edit Pages (S-020): [order] lists every page, shown and hidden, as the owner arranged them; [shown] holds
     * the ones checked. Shown pages come first in that order, then the hidden ones. At least one stays shown.
     */
    fun arrangePages(layout: HomeLayout, order: List<Int>, shown: Set<Int>): HomeLayout {
        val all = order.filter { it in 0 until layout.allPages }.distinct() + (0 until layout.allPages).filter { it !in order }
        val visible = all.filter { it in shown }.ifEmpty { all.take(1) }
        val hidden = all - visible.toSet()
        val renumber = (visible + hidden).withIndex().associate { (new, old) -> old to new }
        return layout.copy(pageCount = visible.size, hiddenPages = hidden.size, items = renumbered(layout.items, renumber))
    }

    private fun renumbered(items: List<HomeItem>, renumber: Map<Int, Int>): List<HomeItem> = items.map { item ->
        val cell = item.place as? Place.Cell ?: return@map item
        item.copy(place = cell.copy(page = renumber[cell.page] ?: cell.page))
    }

    /**
     * Runs [change] on the shown pages alone. The hidden ones (S-020) are set aside, then put back after the
     * shown pages, however many [change] left.
     */
    fun onShown(layout: HomeLayout, change: (HomeLayout) -> HomeLayout?): HomeLayout? {
        if (layout.hiddenPages == 0) return change(layout)
        val hidden = layout.items.filter { (it.place as? Place.Cell)?.let { c -> c.page >= layout.pageCount } == true }
        val out = change(layout.copy(items = layout.items - hidden.toSet(), hiddenPages = 0)) ?: return null
        val shift = out.pageCount - layout.pageCount
        return out.copy(
            items = out.items + hidden.map { it.copy(place = (it.place as Place.Cell).let { c -> c.copy(page = c.page + shift) }) },
            hiddenPages = layout.hiddenPages,
        )
    }
}
