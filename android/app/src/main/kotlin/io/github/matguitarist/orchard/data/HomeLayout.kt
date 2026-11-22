package io.github.matguitarist.orchard.data

import kotlin.math.abs

/** What sits in a cell or a dock slot: an app, a folder, a pinned shortcut, or a widget (S-021, pages only). */
sealed interface ItemKey

/** One app in one profile. The profile is its serial number, which stays the same across reboots. */
data class AppKey(val component: String, val userSerial: Long) : ItemKey {
    val packageName: String get() = component.substringBefore('/')
}

/** A folder, by its number in layout.db (S-012). */
data class FolderKey(val id: Long) : ItemKey

/** A shortcut an app pinned to the Home Screen (S-018): the app's package, the shortcut's id, the profile. */
data class ShortcutKey(val packageName: String, val id: String, val userSerial: Long) : ItemKey

/**
 * A folder's apps in order, the category it was named after, and the name typed for it (S-014).
 * With no name of its own, it shows its category's name, in the current language.
 */
data class Folder(val apps: List<AppKey>, val category: Category, val name: String? = null)

/** Where an item sits: a cell on a Home page, or a slot in the dock. */
sealed interface Place {
    data class Cell(val page: Int, val x: Int, val y: Int) : Place
    data class Dock(val slot: Int) : Place
}

data class HomeItem(val key: ItemKey, val place: Place)

/**
 * The saved Home Screen: how many pages there are and what sits where.
 * [offHome] holds apps taken off the Home Screen (S-008): they stay installed, for the App Library, and new
 * loads don't put them back. [folders] holds what's in each folder item (S-012).
 */
data class HomeLayout(
    /** The pages shown, numbered from 0. */
    val pageCount: Int,
    val items: List<HomeItem>,
    val offHome: Set<AppKey> = emptySet(),
    val folders: Map<FolderKey, Folder> = emptyMap(),
    /**
     * Pages hidden in Edit Pages (S-020), numbered after the shown ones: [pageCount] up to
     * [pageCount] + [hiddenPages] − 1. They keep their items, and the pager never reaches them.
     */
    val hiddenPages: Int = 0,
    /** What each widget item is (S-021). A widget covers its size's cells from its place, its top-left. */
    val widgets: Map<WidgetKey, Widget> = emptyMap(),
    /** Apps the owner hid (S-043): off the pages and the App Library's tiles, found only by search. Part of [offHome]. */
    val hidden: Set<AppKey> = emptySet(),
    /** The Today View's widgets, top to bottom (S-050); null until it was first changed, showing [Today.DEFAULT]. */
    val today: List<Widget>? = null,
    /** The pages' cells across and down (Settings › Home Screen Grid). */
    val grid: Grid = Grid.Default,
) {
    /** Shown and hidden pages, as Edit Pages lists them. */
    val allPages: Int get() = pageCount + hiddenPages

    val dock: List<HomeItem> get() = items.filter { it.place is Place.Dock }.sortedBy { (it.place as Place.Dock).slot }
    fun page(index: Int): List<HomeItem> = items.filter { (it.place as? Place.Cell)?.page == index }
    fun placeOf(key: ItemKey): Place? = items.firstOrNull { it.key == key }?.place

    /** The cells [key] covers across and down: its widget size, or one cell. */
    fun spanOf(key: ItemKey): Pair<Int, Int> = (key as? WidgetKey)?.let { widgets[it] }?.size?.let { it.columns to it.rows } ?: (1 to 1)

    /** The folder [app] is in, or null when it sits on a page or in the dock itself. */
    fun folderOf(app: AppKey): FolderKey? = folders.entries.firstOrNull { app in it.value.apps }?.key

    /** Every app on the Home Screen, folders included. */
    val homeApps: Set<AppKey> get() = items.mapNotNullTo(HashSet()) { it.key as? AppKey } + folders.values.flatMap { it.apps }

    companion object {
        val Empty = HomeLayout(1, emptyList())
    }
}

const val DOCK_SLOTS = 4

/** A folder shows its apps 9 to a page, 3 by 3 (S-013). */
const val FOLDER_PAGE = 9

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
        // An app put back on a page isn't hidden any more.
        val compacted = compact(tidied.copy(offHome = offHome, hidden = tidied.hidden.filterTo(HashSet()) { it in offHome }))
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

    /** Show App: back in its App Library tile. It stays off the pages, where the owner can drag it from there. */
    fun unhide(layout: HomeLayout, app: AppKey): HomeLayout = layout.copy(hidden = layout.hidden - app)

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
    fun move(layout: HomeLayout, key: ItemKey, target: Place): HomeLayout? = onShown(layout) { moveShown(it, key, target) }

    private fun moveShown(layout: HomeLayout, key: ItemKey, target: Place): HomeLayout? {
        val fromFolder = key is AppKey && layout.folderOf(key) != null
        val item = layout.items.firstOrNull { it.key == key }
        if (item == null && !fromFolder) return null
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
            is Place.Cell -> if (key is WidgetKey) placeWidget(without, key, target.page, target) else insert(without, key, target)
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
    fun moveGroup(layout: HomeLayout, lead: ItemKey, others: List<AppKey>, target: Place): HomeLayout? = onShown(layout) { l ->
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
    fun mergeIntoFolder(layout: HomeLayout, app: AppKey, onto: ItemKey, categoryOf: (AppKey) -> Category): HomeLayout? {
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
    private fun insert(layout: HomeLayout, key: ItemKey, cell: Place.Cell): HomeLayout {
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

    /**
     * Adds an Android widget (S-021) to [page]: at the first spot its size fits beside the page's other
     * widgets, the top-left first, as on iOS. The icons there move on to the next free cells, and those
     * past the page's end to the start of the next page. A page with no room for it passes it on.
     */
    fun addWidget(layout: HomeLayout, widget: Widget, page: Int): HomeLayout = onShown(layout) { shown ->
        val key = WidgetKey((shown.widgets.keys.maxOfOrNull { it.id } ?: 0) + 1)
        val with = shown.copy(widgets = shown.widgets + (key to widget))
        (page.coerceIn(0, with.pageCount - 1) until with.pageCount + 1).firstNotNullOf { placeWidget(with, key, it, null) }
    }!!

    /**
     * Resizes widget [key] to [size] where it sits (S-022): a size four columns wide moves to the first
     * column, one that would pass the page's bottom moves up. The icons it now covers move on. Null when it
     * would cover another widget.
     */
    fun resizeWidget(layout: HomeLayout, key: WidgetKey, size: WidgetSize): HomeLayout? = onShown(layout) { l ->
        val widget = l.widgets[key] ?: return@onShown null
        val cell = l.placeOf(key) as? Place.Cell ?: return@onShown null
        if (widget.size == size) return@onShown l
        placeWidget(l.copy(widgets = l.widgets + (key to widget.copy(size = size))), key, cell.page, cell)
    }

    /**
     * Drops widget [key] on widget [onto] (S-027): same size only. Its widgets join the stack at the end and
     * the dropped one shows; its cells are left free. Null when they can't stack.
     */
    fun stackWidget(layout: HomeLayout, key: WidgetKey, onto: WidgetKey): HomeLayout? {
        if (key == onto) return null
        val dropped = layout.widgets[key] ?: return null
        val target = layout.widgets[onto] ?: return null
        if (dropped.size != target.size || layout.placeOf(onto) !is Place.Cell) return null
        val joined = target.copy(stack = target.stack + dropped.members, shown = target.members.size)
        return remove(layout, key).copy(widgets = layout.widgets - key + (onto to joined))
    }

    /** The stack [key] shows its widget at [index] (S-027). */
    fun showInStack(layout: HomeLayout, key: WidgetKey, index: Int): HomeLayout {
        val widget = layout.widgets[key] ?: return layout
        val shown = index.coerceIn(0, widget.stack.size)
        return if (shown == widget.shown) layout else layout.copy(widgets = layout.widgets + (key to widget.copy(shown = shown)))
    }

    /**
     * "Remove from Stack" (S-027): the widget showing leaves stack [key] and goes on the same page as a widget
     * of its own, at the first spot it fits. Null when [key] isn't a stack.
     */
    fun unstack(layout: HomeLayout, key: WidgetKey): HomeLayout? {
        val widget = layout.widgets[key] ?: return null
        if (widget.stack.isEmpty()) return null
        val page = (layout.placeOf(key) as? Place.Cell)?.page ?: return null
        val members = widget.members
        val out = members[widget.shown.coerceIn(members.indices)]
        val rest = members.filterIndexed { i, _ -> i != widget.shown.coerceIn(members.indices) }
        val left = rest.first().copy(size = widget.size, stack = rest.drop(1), shown = widget.shown.coerceAtMost(rest.size - 1), smartRotate = widget.smartRotate && rest.size > 1)
        return addWidget(layout.copy(widgets = layout.widgets + (key to left)), out.copy(size = widget.size), page)
    }

    /** Turns Smart Rotate (S-048) on or off for stack [key]. */
    fun setSmartRotate(layout: HomeLayout, key: WidgetKey, on: Boolean): HomeLayout {
        val widget = layout.widgets[key] ?: return layout
        return layout.copy(widgets = layout.widgets + (key to widget.copy(smartRotate = on)))
    }

    /** Takes a widget off its page and forgets it (S-023). */
    fun removeWidget(layout: HomeLayout, key: WidgetKey): HomeLayout = remove(layout, key).copy(widgets = layout.widgets - key)

    /**
     * Puts widget [key] on [page] at [anchor] (rounded to an even column, and kept inside the page), or at
     * the first spot it fits when [anchor] is null. Null when it would cover another widget.
     */
    private fun placeWidget(layout: HomeLayout, key: WidgetKey, page: Int, anchor: Place.Cell?): HomeLayout? {
        val size = layout.widgets[key]?.size ?: return null
        val g = layout.grid
        val others = covered(layout, page, except = key)
        fun fits(x: Int, y: Int) = x in 0..g.columns - size.columns && y in 0..g.rows - size.rows &&
            cellsOf(g, x, y, size).none { it in others }
        val spot = if (anchor != null) {
            val x = ((anchor.x.coerceIn(0, g.columns - size.columns) + 1) / 2 * 2).coerceAtMost(g.columns - size.columns)
            val y = anchor.y.coerceIn(0, g.rows - size.rows)
            (x to y).takeIf { fits(x, y) } ?: return null
        } else {
            (0 until g.cells).map { it % g.columns to it / g.columns }.firstOrNull { (x, y) -> fits(x, y) } ?: return null
        }
        val placed = layout.copy(
            pageCount = maxOf(layout.pageCount, page + 1),
            items = layout.items.filter { it.key != key } + HomeItem(key, Place.Cell(page, spot.first, spot.second)),
        )
        return reflow(placed, page)
    }

    /**
     * Moves the icons a widget now covers on [page] to the next free cells, keeping their order and every
     * one before them where it is; those that no longer fit start the next page.
     */
    private fun reflow(layout: HomeLayout, page: Int): HomeLayout {
        val g = layout.grid
        val blocked = covered(layout, page)
        val moved = HashMap<ItemKey, Place>()
        val overflow = mutableListOf<HomeItem>()
        var cursor = 0
        for (item in singles(layout.items, page).sortedBy { g.index(it.place as Place.Cell) }) {
            var at = maxOf(g.index(item.place as Place.Cell), cursor)
            while (at < g.cells && at in blocked) at++
            if (at >= g.cells) { overflow += item; continue }
            moved[item.key] = g.cellAt(page, at)
            cursor = at + 1
        }
        var out = layout.copy(items = (layout.items - overflow.toSet()).map { moved[it.key]?.let { p -> it.copy(place = p) } ?: it })
        for (item in overflow.asReversed()) out = insert(out, item.key, Place.Cell(page + 1, 0, 0))
        return out
    }

    /** The cells, as indexes, that [layout]'s widgets cover on [page], leaving out [except]. */
    fun covered(layout: HomeLayout, page: Int, except: WidgetKey? = null): Set<Int> = buildSet {
        for (item in layout.items) {
            val key = item.key as? WidgetKey ?: continue
            val cell = item.place as? Place.Cell ?: continue
            if (key == except || cell.page != page) continue
            val size = layout.widgets[key]?.size ?: continue
            addAll(cellsOf(layout.grid, cell.x, cell.y, size))
        }
    }

    private fun cellsOf(g: Grid, x: Int, y: Int, size: WidgetSize): List<Int> =
        (0 until size.rows).flatMap { dy -> (0 until size.columns).map { dx -> (y + dy) * g.columns + x + dx } }

    /** The cells of [page] an icon can take, in order. */
    private fun freeCells(layout: HomeLayout, page: Int): List<Int> {
        val blocked = covered(layout, page)
        return (0 until layout.grid.cells).filter { it !in blocked }
    }

    /** The one-cell items on [page]: everything but widgets. */
    private fun singles(items: List<HomeItem>, page: Int) = items.filter { it.key !is WidgetKey && (it.place as? Place.Cell)?.page == page }

    /** Every cell taken on every page: by an icon, or under a widget. */
    private fun occupiedCells(layout: HomeLayout): HashSet<Place.Cell> {
        val out = layout.items.filter { it.key !is WidgetKey }.mapNotNullTo(HashSet()) { it.place as? Place.Cell }
        val pages = layout.items.filter { it.key is WidgetKey }.mapNotNullTo(HashSet()) { (it.place as? Place.Cell)?.page }
        for (page in pages) covered(layout, page).mapTo(out) { layout.grid.cellAt(page, it) }
        return out
    }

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
                out = placeWidget(l, key, start, Place.Cell(start, cell.x, cell.y))
                    ?: (start..l.pageCount).firstNotNullOf { placeWidget(l, key, it, null) }
            }
            val icons = here.filter { it.key !is WidgetKey }
            val blocked = covered(out, start).toMutableSet()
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
            val taken = singles(layout.items, page).mapTo(HashSet()) { g.index(it.place as Place.Cell) }
            val free = freeCells(layout, page).firstOrNull { it !in taken }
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
    private fun onShown(layout: HomeLayout, change: (HomeLayout) -> HomeLayout?): HomeLayout? {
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
