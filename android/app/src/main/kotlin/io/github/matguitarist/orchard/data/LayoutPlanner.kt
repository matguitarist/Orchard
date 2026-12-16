package io.github.matguitarist.orchard.data

import kotlin.math.abs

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
     * - an app gone from a profile that was read ([readSerials]) leaves the layout, and its folder
     * - an app of a profile that wasn't read (paused work profile, locked private space) keeps its place
     * - a folder left with one app turns back into that app; an empty one goes
     * - pages left empty are removed, keeping at least one
     * - each app not yet placed goes to the first free cell, in [installed] order, adding pages as needed; with
     *   [newApps] set to App Library only (S-019), it is filed off the pages instead
     */
    fun reconcile(layout: HomeLayout, installed: List<AppKey>, readSerials: Set<Long>, newApps: NewApps = NewApps.HomeScreen): HomeLayout {
        val present = installed.toSet()
        fun stays(app: AppKey) = app.userSerial !in readSerials || app in present
        val folders = layout.folders.mapValues { (_, f) -> f.copy(apps = f.apps.filter(::stays).distinct()) }
        val inFolders = folders.values.flatMapTo(HashSet()) { it.apps }
        val packages = installed.mapTo(HashSet()) { it.packageName to it.userSerial }
        val kept = layout.items.filter {
            when (val key = it.key) {
                is AppKey -> stays(key) && key !in inFolders
                is FolderKey -> key in folders
                // A shortcut goes with its app.
                is ShortcutKey -> key.userSerial !in readSerials || (key.packageName to key.userSerial) in packages
                is WidgetKey -> key in layout.widgets
            }
        }.distinctBy { it.key }
        val tidied = dissolveSmallFolders(layout.copy(items = kept, folders = folders))
        val offHome = tidied.offHome.filterTo(HashSet()) { stays(it) }
        val locked = tidied.locked.filterTo(HashSet()) { stays(it) }
        // An app put back on a page isn't hidden any more.
        val compacted = compact(tidied.copy(offHome = offHome, hidden = tidied.hidden.filterTo(HashSet()) { it in offHome }, locked = locked))
        val placed = compacted.homeApps + compacted.offHome
        if (newApps == NewApps.AppLibraryOnly) {
            return compacted.copy(offHome = compacted.offHome + installed.filter { it !in placed })
        }
        // New apps go to the shown pages only, never onto a hidden one.
        return onShown(compacted) { shown -> placeNew(shown, installed, placed) }!!
    }

    private fun placeNew(compacted: HomeLayout, installed: List<AppKey>, placed: Set<AppKey>): HomeLayout {
        val occupied = occupiedCells(compacted)
        var pageCount = compacted.pageCount
        val added = mutableListOf<HomeItem>()
        var next = 0 // cells before this index are known to be taken
        for (app in installed.distinct()) {
            if (app in placed) continue
            while (compacted.grid.cellAt(next) in occupied) next++
            val cell = compacted.grid.cellAt(next)
            occupied += cell
            pageCount = maxOf(pageCount, cell.page + 1)
            added += HomeItem(app, cell)
        }
        return compacted.copy(pageCount = pageCount, items = compacted.items + added)
    }

    /** A folder with one app becomes that app, in the folder's place; one with none goes. */
    private fun dissolveSmallFolders(layout: HomeLayout): HomeLayout {
        val small = layout.folders.filterValues { it.apps.size < 2 }
        if (small.isEmpty()) return layout
        val items = layout.items.mapNotNull { item ->
            val folder = small[item.key] ?: return@mapNotNull item
            folder.apps.firstOrNull()?.let { item.copy(key = it) }
        }
        return layout.copy(items = items, folders = layout.folders - small.keys)
    }

    /** "Remove from Home Screen" (S-008): the app leaves its place, or its folder, and stays off the pages. */
    fun removeFromHome(layout: HomeLayout, app: AppKey): HomeLayout {
        val out = if (layout.folderOf(app) != null) takeFromFolder(layout, app) else remove(layout, app)
        return out.copy(offHome = out.offHome + app)
    }

    /** Hide App (S-043): off the pages, out of the tiles; App Library search still finds it. */
    fun hide(layout: HomeLayout, app: AppKey): HomeLayout {
        val off = if (app in layout.homeApps) removeFromHome(layout, app) else layout.copy(offHome = layout.offHome + app)
        return off.copy(hidden = off.hidden + app)
    }

    /**
     * The App Library menu's Add to Home Screen (S-058): the first free cell of the shown pages, with a page more
     * when they're full. Already on a page, in the dock or in a folder: nothing changes.
     */
    fun addToHome(layout: HomeLayout, app: AppKey): HomeLayout {
        if (app in layout.homeApps) return layout
        val placed = onShown(layout) { placeNew(it, listOf(app), it.homeApps) }!!
        return backOnHome(placed, listOf(app))
    }

    /** Show App: back in its App Library tile. It stays off the pages, where the owner can drag it from there. */
    fun unhide(layout: HomeLayout, app: AppKey): HomeLayout = layout.copy(hidden = layout.hidden - app)

    /** Require or stop requiring biometrics to open [app]. */
    fun setLocked(layout: HomeLayout, app: AppKey, locked: Boolean): HomeLayout =
        layout.copy(locked = if (locked) layout.locked + app else layout.locked - app)

    /** Takes [app] out of its folder. A folder left with one app turns back into that app (S-012). */
    fun takeFromFolder(layout: HomeLayout, app: AppKey): HomeLayout {
        val key = layout.folderOf(app) ?: return layout
        val folder = layout.folders.getValue(key)
        return dissolveSmallFolders(layout.copy(folders = layout.folders + (key to folder.copy(apps = folder.apps - app))))
    }

    /**
     * Edit mode (S-007): moves [key] to [target], iOS style. An app dragged out of a folder leaves it first.
     * - Leaving a cell, it leaves a gap: nothing else on the page moves for it, as on iOS 18 and later.
     * - Landing on a taken cell pushes the items from there forward one cell, up to the first gap; when the
     *   page is full, its last item goes to the start of the next page (made if needed), and so on.
     * - The dock holds [DOCK_SLOTS] items in order; a full dock refuses the drop (null).
     * Empty pages stay until edit mode ends ([compact]).
     */
    fun move(layout: HomeLayout, key: ItemKey, target: Place): HomeLayout? = onShown(layout) { moveShown(it, key, target) }?.let { backOnHome(it, listOf(key)) }

    /** Apps dragged out of the App Library onto a page, the dock or a folder are on the Home Screen again, and not hidden. */
    private fun backOnHome(layout: HomeLayout, keys: List<ItemKey>): HomeLayout {
        val apps = keys.filterIsInstance<AppKey>().filter { it in layout.offHome || it in layout.hidden }
        if (apps.isEmpty()) return layout
        return layout.copy(offHome = layout.offHome - apps.toSet(), hidden = layout.hidden - apps.toSet())
    }

    private fun moveShown(layout: HomeLayout, key: ItemKey, target: Place): HomeLayout? {
        val fromFolder = key is AppKey && layout.folderOf(key) != null
        val item = layout.items.firstOrNull { it.key == key }
        // An app that isn't placed yet comes from the App Library (S-058); anything else must be somewhere.
        if (item == null && !fromFolder && key !is AppKey) return null
        if (item?.place == target) return layout
        if (key is WidgetKey && target !is Place.Cell) return null
        // Onto a taken cell of its own page: only the icons between that cell and the nearest gap make room.
        val from = item?.place as? Place.Cell
        if (from != null && !fromFolder && key !is WidgetKey && target is Place.Cell && target.page == from.page &&
            layout.items.any { it.key !is WidgetKey && it.place == target }
        ) {
            reorderOnPage(layout, item, from, target)?.let { return it }
        }
        val without = if (fromFolder) takeFromFolder(layout, key) else lift(layout, key)
        return when (target) {
            is Place.Dock -> intoDock(without, key, target.slot)
            is Place.Cell -> if (key is WidgetKey) WidgetPlanner.placeWidget(without, key, target.page, target) else insert(without, key, target)
        }
    }

    /** Puts [key], already lifted, in the dock at [slot]; the ones from there move right. Null when the dock is full. */
    private fun intoDock(layout: HomeLayout, key: ItemKey, slot: Int): HomeLayout? {
        val dock = layout.dock.map { it.key }
        if (dock.size >= DOCK_SLOTS) return null
        val order = dock.toMutableList().apply { add(slot.coerceIn(0, dock.size), key) }
        return layout.copy(
            items = layout.items.filter { it.place !is Place.Dock } + order.mapIndexed { s, k -> HomeItem(k, Place.Dock(s)) },
        )
    }

    /**
     * Several apps carried together (S-057): [lead] lands on [target] as [move] puts it, and [others] follow it
     * in the order they joined: on a page, each in the cell after the one before, pushing the others on as a drop
     * does; in the dock, each in the slot after. They all leave their own places first, cells left empty.
     * Null when the dock hasn't room for them all.
     */
    fun moveGroup(layout: HomeLayout, lead: ItemKey, others: List<AppKey>, target: Place): HomeLayout? = moveGroupShown(layout, lead, others, target)?.let { backOnHome(it, listOf(lead) + others) }

    private fun moveGroupShown(layout: HomeLayout, lead: ItemKey, others: List<AppKey>, target: Place): HomeLayout? = onShown(layout) { l ->
        val rest = others.filter { it != lead }.distinct()
        if (rest.isEmpty()) return@onShown moveShown(l, lead, target)
        if (lead is WidgetKey) return@onShown null
        var out = rest.fold(l) { acc, k -> if (acc.folderOf(k) != null) takeFromFolder(acc, k) else lift(acc, k) }
        if (target is Place.Dock && out.dock.count { it.key != lead } + 1 + rest.size > DOCK_SLOTS) return@onShown null
        out = moveShown(out, lead, target) ?: return@onShown null
        var prev = out.placeOf(lead) ?: return@onShown null
        for (k in rest) {
            out = when (val p = prev) {
                is Place.Dock -> intoDock(out, k, p.slot + 1)
                is Place.Cell -> insert(out, k, out.grid.cellAt(p.page * out.grid.cells + out.grid.index(p) + 1))
            } ?: return@onShown null
            prev = out.placeOf(k) ?: return@onShown null
        }
        out
    }

    /**
     * Several apps dropped together on an app or a folder (S-057): the first makes the folder or joins it
     * ([mergeIntoFolder]), and the rest go in after it, in order. Null when the first can't.
     */
    fun mergeGroup(layout: HomeLayout, apps: List<AppKey>, onto: ItemKey, categoryOf: (AppKey) -> Category): HomeLayout? {
        val group = apps.filter { it != onto }.distinct()
        val first = group.firstOrNull() ?: return null
        var out = mergeIntoFolder(layout, first, onto, categoryOf) ?: return null
        val folder = out.folderOf(first) ?: return null
        for (app in group.drop(1)) out = mergeIntoFolder(out, app, folder, categoryOf) ?: out
        return out
    }

    /**
     * Drops [app] on [onto] (S-012): onto a folder, the app joins it at the end; onto another app, the two
     * become a folder in that app's place, named after their category ([categoryOf]; the target's wins, unless
     * it has none). Null when it can't: onto itself, or onto something that isn't on a page or in the dock.
     */
    fun mergeIntoFolder(layout: HomeLayout, app: AppKey, onto: ItemKey, categoryOf: (AppKey) -> Category): HomeLayout? =
        mergeShown(layout, app, onto, categoryOf)?.let { backOnHome(it, listOf(app)) }

    private fun mergeShown(layout: HomeLayout, app: AppKey, onto: ItemKey, categoryOf: (AppKey) -> Category): HomeLayout? {
        if (onto == app || layout.folderOf(app) == onto) return null
        if (layout.items.none { it.key == onto }) return null
        val without = if (layout.folderOf(app) != null) takeFromFolder(layout, app) else lift(layout, app)
        val target = without.items.firstOrNull { it.key == onto } ?: return null
        return when (onto) {
            is FolderKey -> {
                val folder = without.folders.getValue(onto)
                without.copy(folders = without.folders + (onto to folder.copy(apps = folder.apps + app)))
            }
            // A shortcut isn't an app, and a widget isn't one: nothing to merge with.
            is ShortcutKey, is WidgetKey -> null
            is AppKey -> {
                val id = FolderKey((without.folders.keys.maxOfOrNull { it.id } ?: 0) + 1)
                val mine = categoryOf(onto)
                val category = if (mine == Category.Other) categoryOf(app) else mine
                without.copy(
                    items = without.items.map { if (it === target) HomeItem(id, it.place) else it },
                    folders = without.folders + (id to Folder(listOf(onto, app), category)),
                )
            }
        }
    }

    /** Moves [app] to position [index] inside its folder (S-013). */
    fun reorderInFolder(layout: HomeLayout, folder: FolderKey, app: AppKey, index: Int): HomeLayout {
        val f = layout.folders[folder] ?: return layout
        if (app !in f.apps) return layout
        val order = (f.apps - app).toMutableList().apply { add(index.coerceIn(0, size), app) }
        return layout.copy(folders = layout.folders + (folder to f.copy(apps = order)))
    }

    /** Names a folder (S-014). A blank name gives it back its category's name. */
    /** One UI's folder color (S-062); null gives back the plain folder. */
    fun recolorFolder(layout: HomeLayout, folder: FolderKey, color: FolderColor?): HomeLayout {
        val f = layout.folders[folder] ?: return layout
        return layout.copy(folders = layout.folders + (folder to f.copy(color = color)))
    }

    fun renameFolder(layout: HomeLayout, folder: FolderKey, name: String): HomeLayout {
        val f = layout.folders[folder] ?: return layout
        return layout.copy(folders = layout.folders + (folder to f.copy(name = name.trim().ifEmpty { null })))
    }

    /**
     * Picks [key] up to move it (a drag, a drop into a folder): out of a cell it leaves the cell empty and nothing
     * else on the page moves, as on iOS 18 and later; out of the dock, the dock closes up.
     */
    private fun lift(layout: HomeLayout, key: ItemKey): HomeLayout {
        val item = layout.items.firstOrNull { it.key == key } ?: return layout
        return if (item.place is Place.Cell) layout.copy(items = layout.items - item) else remove(layout, key)
    }

    /**
     * Takes [key] out: the items after it on its page slide back to the first gap, around widgets; the dock
     * closes up. A widget leaves its cells empty and keeps its record, for a move.
     */
    fun remove(layout: HomeLayout, key: ItemKey): HomeLayout {
        val item = layout.items.firstOrNull { it.key == key } ?: return layout
        val rest = layout.items - item
        return when (val place = item.place) {
            is Place.Dock -> layout.copy(
                items = rest.filter { it.place !is Place.Dock } +
                    rest.filter { it.place is Place.Dock }.sortedBy { (it.place as Place.Dock).slot }
                        .mapIndexed { slot, it -> it.copy(place = Place.Dock(slot)) },
            )
            is Place.Cell -> {
                if (key is WidgetKey) return layout.copy(items = rest)
                val free = freeCells(layout, place.page)
                val g = layout.grid
                val byIndex = singles(rest, place.page).associateBy { g.index(it.place as Place.Cell) }
                val moved = HashMap<ItemKey, Place>()
                var k = free.indexOf(g.index(place)) + 1
                while (k in 1 until free.size) {
                    val next = byIndex[free[k]] ?: break
                    moved[next.key] = g.cellAt(place.page, free[k - 1])
                    k++
                }
                layout.copy(items = rest.map { moved[it.key]?.let { p -> it.copy(place = p) } ?: it })
            }
        }
    }

    /**
     * [item] dropped on a taken cell of its own page: only the icons between that cell and the nearest gap move,
     * one step toward the gap; its old cell counts as one, and on a tie the gap on its side wins.
     */
    private fun reorderOnPage(layout: HomeLayout, item: HomeItem, from: Place.Cell, target: Place.Cell): HomeLayout? {
        val g = layout.grid
        val free = freeCells(layout, from.page)
        val a = free.indexOf(g.index(from))
        val b = free.indexOf(g.index(target))
        if (a < 0 || b < 0) return null
        val byIndex = singles(layout.items - item, from.page).associateBy { g.index(it.place as Place.Cell) }
        val gaps = free.indices.filter { byIndex[free[it]] == null }
        val gap = gaps.minWithOrNull(compareBy({ abs(it - b) }, { if ((it < b) == (a < b)) 0 else 1 })) ?: return null
        val moved = HashMap<ItemKey, Place>()
        if (gap < b) for (k in gap + 1..b) byIndex[free[k]]?.let { moved[it.key] = g.cellAt(from.page, free[k - 1]) }
        else for (k in b until gap) byIndex[free[k]]?.let { moved[it.key] = g.cellAt(from.page, free[k + 1]) }
        moved[item.key] = g.cellAt(from.page, free[b])
        return layout.copy(items = layout.items.map { moved[it.key]?.let { p -> it.copy(place = p) } ?: it })
    }

    /** Puts a one-cell item at [cell], or the first cell after it a widget doesn't cover, pushing the others on. */
    internal fun insert(layout: HomeLayout, key: ItemKey, cell: Place.Cell): HomeLayout {
        val pageCount = maxOf(layout.pageCount, cell.page + 1)
        val g = layout.grid
        val free = freeCells(layout, cell.page)
        val start = free.indexOfFirst { it >= g.index(cell) }
        if (start < 0) return insert(layout.copy(pageCount = pageCount), key, Place.Cell(cell.page + 1, 0, 0))
        val byIndex = singles(layout.items, cell.page).associateBy { g.index(it.place as Place.Cell) }
        var end = start
        while (end < free.size && byIndex[free[end]] != null) end++
        // Items start..end−1 move forward one free cell; with no gap left on the page, the last one moves on.
        val overflow = if (end == free.size) byIndex[free.last()] else null
        val moved = HashMap<ItemKey, Place>()
        val lastShifted = if (overflow == null) end else free.size - 1
        for (k in start until lastShifted) {
            moved[byIndex.getValue(free[k]).key] = g.cellAt(cell.page, free[k + 1])
        }
        val items = layout.items.filter { it.key != overflow?.key }.map { moved[it.key]?.let { p -> it.copy(place = p) } ?: it } +
            HomeItem(key, g.cellAt(cell.page, free[start]))
        val placed = layout.copy(pageCount = pageCount, items = items)
        return if (overflow == null) placed else insert(placed, overflow.key, Place.Cell(cell.page + 1, 0, 0))
    }

    /**
     * A shortcut an app asked to pin (S-018) goes to the first free cell, from the first page on, with a new
     * page when they're all full. Already there: nothing changes.
     */
    fun addShortcut(layout: HomeLayout, key: ShortcutKey): HomeLayout = onShown(layout) { addShortcutShown(it, key) }!!

    private fun addShortcutShown(layout: HomeLayout, key: ShortcutKey): HomeLayout {
        if (layout.items.any { it.key == key }) return layout
        val occupied = occupiedCells(layout)
        var next = 0
        while (layout.grid.cellAt(next) in occupied) next++
        val cell = layout.grid.cellAt(next)
        return layout.copy(pageCount = maxOf(layout.pageCount, cell.page + 1), items = layout.items + HomeItem(key, cell))
    }

    /** Where "Move to page" puts an item: the page's first free cell, or its last cell when it's full. */
    fun firstFreeCell(layout: HomeLayout, page: Int): Place.Cell {
        val g = layout.grid
        val taken = singles(layout.items, page).mapTo(HashSet()) { g.index(it.place as Place.Cell) } + covered(layout, page)
        val free = (0 until g.cells).firstOrNull { it !in taken } ?: (g.cells - 1)
        return g.cellAt(page, free)
    }

    fun addWidget(layout: HomeLayout, widget: Widget, page: Int): HomeLayout = WidgetPlanner.addWidget(layout, widget, page)

    fun resizeWidget(layout: HomeLayout, key: WidgetKey, size: WidgetSize): HomeLayout? = WidgetPlanner.resizeWidget(layout, key, size)

    fun stackWidget(layout: HomeLayout, key: WidgetKey, onto: WidgetKey): HomeLayout? = WidgetPlanner.stackWidget(layout, key, onto)

    fun showInStack(layout: HomeLayout, key: WidgetKey, index: Int): HomeLayout = WidgetPlanner.showInStack(layout, key, index)

    fun unstack(layout: HomeLayout, key: WidgetKey): HomeLayout? = WidgetPlanner.unstack(layout, key)

    fun setSmartRotate(layout: HomeLayout, key: WidgetKey, on: Boolean): HomeLayout = WidgetPlanner.setSmartRotate(layout, key, on)

    fun reorderStack(layout: HomeLayout, key: WidgetKey, from: Int, to: Int): HomeLayout = WidgetPlanner.reorderStack(layout, key, from, to)

    fun removeFromStack(layout: HomeLayout, key: WidgetKey, index: Int): Pair<HomeLayout, Widget?> = WidgetPlanner.removeFromStack(layout, key, index)

    fun removeWidget(layout: HomeLayout, key: WidgetKey): HomeLayout = WidgetPlanner.removeWidget(layout, key)

    fun covered(layout: HomeLayout, page: Int, except: WidgetKey? = null): Set<Int> = WidgetPlanner.covered(layout, page, except)

    /** The cells of [page] an icon can take, in order. */
    internal fun freeCells(layout: HomeLayout, page: Int): List<Int> {
        val blocked = covered(layout, page)
        return (0 until layout.grid.cells).filter { it !in blocked }
    }

    /** The one-cell items on [page]: everything but widgets. */
    internal fun singles(items: List<HomeItem>, page: Int) = items.filter { it.key !is WidgetKey && (it.place as? Place.Cell)?.page == page }

    /** Every cell taken on every page: by an icon, or under a widget. */
    private fun occupiedCells(layout: HomeLayout): HashSet<Place.Cell> {
        val out = layout.items.filter { it.key !is WidgetKey }.mapNotNullTo(HashSet()) { it.place as? Place.Cell }
        val pages = layout.items.filter { it.key is WidgetKey }.mapNotNullTo(HashSet()) { (it.place as? Place.Cell)?.page }
        for (page in pages) covered(layout, page).mapTo(out) { layout.grid.cellAt(page, it) }
        return out
    }

    fun regrid(layout: HomeLayout, grid: Grid): HomeLayout = GridPlanner.regrid(layout, grid)

    fun compact(layout: HomeLayout): HomeLayout = GridPlanner.compact(layout)

    fun arrangePages(layout: HomeLayout, order: List<Int>, shown: Set<Int>): HomeLayout = GridPlanner.arrangePages(layout, order, shown)

    private fun onShown(layout: HomeLayout, change: (HomeLayout) -> HomeLayout?): HomeLayout? = GridPlanner.onShown(layout, change)
}
