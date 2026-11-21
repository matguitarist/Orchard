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

/** The saved Home Screen: how many pages there are and what sits where. */
data class HomeLayout(val pageCount: Int, val items: List<HomeItem>) {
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
        val kept = layout.items
            .filter { it.app.userSerial !in readSerials || it.app in present }
            .distinctBy { it.app }
        val compacted = dropEmptyPages(HomeLayout(layout.pageCount, kept))
        val placed = compacted.items.mapTo(HashSet()) { it.app }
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
        return HomeLayout(pageCount, compacted.items + added)
    }

    private fun cellAt(index: Int) = Place.Cell(
        page = index / CELLS_PER_PAGE,
        x = index % COLUMNS,
        y = (index % CELLS_PER_PAGE) / COLUMNS,
    )

    private fun dropEmptyPages(layout: HomeLayout): HomeLayout {
        val used = layout.items.mapNotNull { (it.place as? Place.Cell)?.page }.toSortedSet()
        if (used.size == layout.pageCount) return layout
        val renumber = used.withIndex().associate { (new, old) -> old to new }
        val items = layout.items.map { item ->
            val cell = item.place as? Place.Cell ?: return@map item
            item.copy(place = cell.copy(page = renumber.getValue(cell.page)))
        }
        return HomeLayout(maxOf(1, used.size), items)
    }
}
