package io.github.matguitarist.orchard.data

/** One app in one profile. The profile is its serial number, which stays the same across reboots. */
data class AppKey(val component: String, val userSerial: Long) {
    val packageName: String get() = component.substringBefore('/')
}

/** Where an item sits: a cell on a Home page, or a slot in the dock. */
sealed interface Place {
    data class Cell(val page: Int, val x: Int, val y: Int) : Place
    data class Dock(val slot: Int) : Place
}

data class HomeItem(val app: AppKey, val place: Place)

/**
 * The saved Home Screen: how many pages there are and what sits where.
 * [offHome] holds apps taken off the Home Screen (S-008): they stay installed, for the App Library, and new
 * loads don't put them back.
 */
data class HomeLayout(val pageCount: Int, val items: List<HomeItem>, val offHome: Set<AppKey> = emptySet()) {
    val dock: List<HomeItem> get() = items.filter { it.place is Place.Dock }.sortedBy { (it.place as Place.Dock).slot }
    fun page(index: Int): List<HomeItem> = items.filter { (it.place as? Place.Cell)?.page == index }

    companion object {
        val Empty = HomeLayout(1, emptyList())
    }
}

const val DOCK_SLOTS = 4

/** The rules that build and update the layout. Pure, so the unit tests cover them. */
object LayoutPlanner {
    /**
     * The first launch: the dock gets the apps of [dockPackages] (in the personal profile, the first
     * launcher activity of each), and every other app fills the pages in [installed] order.
     * [installed] is already sorted by label.
     */
    fun first(installed: List<AppKey>, dockPackages: List<String>, personalSerial: Long): HomeLayout {
        val dock = dockPackages.distinct()
            .mapNotNull { pkg -> installed.firstOrNull { it.packageName == pkg && it.userSerial == personalSerial } }
            .take(DOCK_SLOTS)
            .mapIndexed { slot, app -> HomeItem(app, Place.Dock(slot)) }
        return reconcile(HomeLayout(1, dock), installed, installed.map { it.userSerial }.toSet() + personalSerial)
    }

    /**
     * Brings a saved layout up to date with what's installed:
     * - an app gone from a profile that was read ([readSerials]) leaves the layout
     * - an app of a profile that wasn't read (paused work profile, locked private space) keeps its place
     * - pages left empty are removed, keeping at least one
     * - each app not yet placed goes to the first free cell, in [installed] order, adding pages as needed
     */
    fun reconcile(layout: HomeLayout, installed: List<AppKey>, readSerials: Set<Long>): HomeLayout {
        val present = installed.toSet()
        fun stays(app: AppKey) = app.userSerial !in readSerials || app in present
        val kept = layout.items.filter { stays(it.app) }.distinctBy { it.app }
        val compacted = compact(layout.copy(items = kept, offHome = layout.offHome.filterTo(HashSet()) { stays(it) }))
        val placed = compacted.items.mapTo(HashSet()) { it.app } + compacted.offHome
        val occupied = compacted.items.mapNotNullTo(HashSet()) { it.place as? Place.Cell }
        var pageCount = compacted.pageCount
        val added = mutableListOf<HomeItem>()
        var next = 0 // cells before this index are known to be taken
        for (app in installed.distinct()) {
            if (app in placed) continue
            while (cellAt(next) in occupied) next++
            val cell = cellAt(next)
            occupied += cell
            pageCount = maxOf(pageCount, cell.page + 1)
            added += HomeItem(app, cell)
        }
        return compacted.copy(pageCount = pageCount, items = compacted.items + added)
    }

    /** "Remove from Home Screen" (S-008): the app leaves its place and stays off the pages. */
    fun removeFromHome(layout: HomeLayout, app: AppKey): HomeLayout =
        remove(layout, app).let { it.copy(offHome = it.offHome + app) }

    /**
     * Edit mode (S-007): moves [app] to [target], iOS style.
     * - Leaving a page, the apps after it on that page slide back one cell, up to the first gap.
     * - Landing on a taken cell pushes the apps from there forward one cell, up to the first gap; when the
     *   page is full, its last app goes to the start of the next page (made if needed), and so on.
     * - The dock holds [DOCK_SLOTS] apps in order; a full dock refuses the drop (null).
     * Empty pages stay until edit mode ends ([compact]).
     */
    fun move(layout: HomeLayout, app: AppKey, target: Place): HomeLayout? {
        val item = layout.items.firstOrNull { it.app == app } ?: return null
        if (item.place == target) return layout
        val without = remove(layout, app)
        return when (target) {
            is Place.Dock -> {
                val dock = without.dock.map { it.app }
                if (dock.size >= DOCK_SLOTS) return null
                val order = dock.toMutableList().apply { add(target.slot.coerceIn(0, dock.size), app) }
                without.copy(
                    items = without.items.filter { it.place !is Place.Dock } + order.mapIndexed { slot, a -> HomeItem(a, Place.Dock(slot)) },
                )
            }
            is Place.Cell -> insert(without, app, target)
        }
    }

    /** Takes [app] out: the apps after it on its page slide back to the first gap; the dock closes up. */
    fun remove(layout: HomeLayout, app: AppKey): HomeLayout {
        val item = layout.items.firstOrNull { it.app == app } ?: return layout
        val rest = layout.items - item
        return when (val place = item.place) {
            is Place.Dock -> layout.copy(
                items = rest.filter { it.place !is Place.Dock } +
                    rest.filter { it.place is Place.Dock }.sortedBy { (it.place as Place.Dock).slot }
                        .mapIndexed { slot, it -> it.copy(place = Place.Dock(slot)) },
            )
            is Place.Cell -> {
                val byIndex = rest.filter { (it.place as? Place.Cell)?.page == place.page }.associateBy { index(it.place as Place.Cell) }
                val moved = HashMap<AppKey, Place>()
                var k = index(place) + 1
                while (k < CELLS_PER_PAGE) {
                    val next = byIndex[k] ?: break
                    moved[next.app] = cellAt(place.page, k - 1)
                    k++
                }
                layout.copy(items = rest.map { moved[it.app]?.let { p -> it.copy(place = p) } ?: it })
            }
        }
    }

    private fun insert(layout: HomeLayout, app: AppKey, cell: Place.Cell): HomeLayout {
        val pageCount = maxOf(layout.pageCount, cell.page + 1)
        val byIndex = layout.items.filter { (it.place as? Place.Cell)?.page == cell.page }.associateBy { index(it.place as Place.Cell) }
        val start = index(cell)
        var end = start
        while (end < CELLS_PER_PAGE && byIndex[end] != null) end++
        // Apps start..end−1 move forward one cell; with no gap left on the page, the last one moves on.
        val overflow = if (end == CELLS_PER_PAGE) byIndex[CELLS_PER_PAGE - 1] else null
        val moved = HashMap<AppKey, Place>()
        val lastShifted = if (overflow == null) end else CELLS_PER_PAGE - 1
        for (k in start until lastShifted) {
            moved[byIndex.getValue(k).app] = cellAt(cell.page, k + 1)
        }
        val items = layout.items.filter { it.app != overflow?.app }.map { moved[it.app]?.let { p -> it.copy(place = p) } ?: it } +
            HomeItem(app, cellAt(cell.page, start))
        val placed = layout.copy(pageCount = pageCount, items = items)
        return if (overflow == null) placed else insert(placed, overflow.app, Place.Cell(cell.page + 1, 0, 0))
    }

    /** Where "Move to page" puts an app: the page's first free cell, or its last cell when it's full. */
    fun firstFreeCell(layout: HomeLayout, page: Int): Place.Cell {
        val taken = layout.page(page).mapTo(HashSet()) { index(it.place as Place.Cell) }
        val free = (0 until CELLS_PER_PAGE).firstOrNull { it !in taken } ?: (CELLS_PER_PAGE - 1)
        return cellAt(page, free)
    }

    private fun index(cell: Place.Cell) = cell.y * COLUMNS + cell.x
    private fun cellAt(page: Int, index: Int) = Place.Cell(page, index % COLUMNS, index / COLUMNS)

    private fun cellAt(index: Int) = Place.Cell(
        page = index / CELLS_PER_PAGE,
        x = index % COLUMNS,
        y = (index % CELLS_PER_PAGE) / COLUMNS,
    )

    /** Removes pages with nothing on them, keeping at least one: on reconcile, and when edit mode ends. */
    fun compact(layout: HomeLayout): HomeLayout {
        val used = layout.items.mapNotNull { (it.place as? Place.Cell)?.page }.toSortedSet()
        if (used.size == layout.pageCount) return layout
        val renumber = used.withIndex().associate { (new, old) -> old to new }
        val items = layout.items.map { item ->
            val cell = item.place as? Place.Cell ?: return@map item
            item.copy(place = cell.copy(page = renumber.getValue(cell.page)))
        }
        return layout.copy(pageCount = maxOf(1, used.size), items = items)
    }
}
