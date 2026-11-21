package io.github.matguitarist.orchard.data

/** What sits in a cell or a dock slot: an app, a folder, or a pinned shortcut. */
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
    val pageCount: Int,
    val items: List<HomeItem>,
    val offHome: Set<AppKey> = emptySet(),
    val folders: Map<FolderKey, Folder> = emptyMap(),
) {
    val dock: List<HomeItem> get() = items.filter { it.place is Place.Dock }.sortedBy { (it.place as Place.Dock).slot }
    fun page(index: Int): List<HomeItem> = items.filter { (it.place as? Place.Cell)?.page == index }
    fun placeOf(key: ItemKey): Place? = items.firstOrNull { it.key == key }?.place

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
            }
        }.distinctBy { it.key }
        val tidied = dissolveSmallFolders(layout.copy(items = kept, folders = folders))
        val compacted = compact(tidied.copy(offHome = tidied.offHome.filterTo(HashSet()) { stays(it) }))
        val placed = compacted.homeApps + compacted.offHome
        val occupied = compacted.items.mapNotNullTo(HashSet()) { it.place as? Place.Cell }
        var pageCount = compacted.pageCount
        if (newApps == NewApps.AppLibraryOnly) {
            return compacted.copy(offHome = compacted.offHome + installed.filter { it !in placed })
        }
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

    /** Takes [app] out of its folder. A folder left with one app turns back into that app (S-012). */
    fun takeFromFolder(layout: HomeLayout, app: AppKey): HomeLayout {
        val key = layout.folderOf(app) ?: return layout
        val folder = layout.folders.getValue(key)
        return dissolveSmallFolders(layout.copy(folders = layout.folders + (key to folder.copy(apps = folder.apps - app))))
    }

    /**
     * Edit mode (S-007): moves [key] to [target], iOS style. An app dragged out of a folder leaves it first.
     * - Leaving a page, the items after it on that page slide back one cell, up to the first gap.
     * - Landing on a taken cell pushes the items from there forward one cell, up to the first gap; when the
     *   page is full, its last item goes to the start of the next page (made if needed), and so on.
     * - The dock holds [DOCK_SLOTS] items in order; a full dock refuses the drop (null).
     * Empty pages stay until edit mode ends ([compact]).
     */
    fun move(layout: HomeLayout, key: ItemKey, target: Place): HomeLayout? {
        val fromFolder = key is AppKey && layout.folderOf(key) != null
        val item = layout.items.firstOrNull { it.key == key }
        if (item == null && !fromFolder) return null
        if (item?.place == target) return layout
        val without = if (fromFolder) takeFromFolder(layout, key as AppKey) else remove(layout, key)
        return when (target) {
            is Place.Dock -> {
                val dock = without.dock.map { it.key }
                if (dock.size >= DOCK_SLOTS) return null
                val order = dock.toMutableList().apply { add(target.slot.coerceIn(0, dock.size), key) }
                without.copy(
                    items = without.items.filter { it.place !is Place.Dock } + order.mapIndexed { slot, k -> HomeItem(k, Place.Dock(slot)) },
                )
            }
            is Place.Cell -> insert(without, key, target)
        }
    }

    /**
     * Drops [app] on [onto] (S-012): onto a folder, the app joins it at the end; onto another app, the two
     * become a folder in that app's place, named after their category ([categoryOf]; the target's wins, unless
     * it has none). Null when it can't: onto itself, or onto something that isn't on a page or in the dock.
     */
    fun mergeIntoFolder(layout: HomeLayout, app: AppKey, onto: ItemKey, categoryOf: (AppKey) -> Category): HomeLayout? {
        if (onto == app || layout.folderOf(app) == onto) return null
        if (layout.items.none { it.key == onto }) return null
        val without = if (layout.folderOf(app) != null) takeFromFolder(layout, app) else remove(layout, app)
        val target = without.items.firstOrNull { it.key == onto } ?: return null
        return when (onto) {
            is FolderKey -> {
                val folder = without.folders.getValue(onto)
                without.copy(folders = without.folders + (onto to folder.copy(apps = folder.apps + app)))
            }
            // A shortcut isn't an app: nothing to merge with.
            is ShortcutKey -> null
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

    /** Takes [key] out: the items after it on its page slide back to the first gap; the dock closes up. */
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
                val byIndex = rest.filter { (it.place as? Place.Cell)?.page == place.page }.associateBy { index(it.place as Place.Cell) }
                val moved = HashMap<ItemKey, Place>()
                var k = index(place) + 1
                while (k < CELLS_PER_PAGE) {
                    val next = byIndex[k] ?: break
                    moved[next.key] = cellAt(place.page, k - 1)
                    k++
                }
                layout.copy(items = rest.map { moved[it.key]?.let { p -> it.copy(place = p) } ?: it })
            }
        }
    }

    private fun insert(layout: HomeLayout, key: ItemKey, cell: Place.Cell): HomeLayout {
        val pageCount = maxOf(layout.pageCount, cell.page + 1)
        val byIndex = layout.items.filter { (it.place as? Place.Cell)?.page == cell.page }.associateBy { index(it.place as Place.Cell) }
        val start = index(cell)
        var end = start
        while (end < CELLS_PER_PAGE && byIndex[end] != null) end++
        // Items start..end−1 move forward one cell; with no gap left on the page, the last one moves on.
        val overflow = if (end == CELLS_PER_PAGE) byIndex[CELLS_PER_PAGE - 1] else null
        val moved = HashMap<ItemKey, Place>()
        val lastShifted = if (overflow == null) end else CELLS_PER_PAGE - 1
        for (k in start until lastShifted) {
            moved[byIndex.getValue(k).key] = cellAt(cell.page, k + 1)
        }
        val items = layout.items.filter { it.key != overflow?.key }.map { moved[it.key]?.let { p -> it.copy(place = p) } ?: it } +
            HomeItem(key, cellAt(cell.page, start))
        val placed = layout.copy(pageCount = pageCount, items = items)
        return if (overflow == null) placed else insert(placed, overflow.key, Place.Cell(cell.page + 1, 0, 0))
    }

    /**
     * A shortcut an app asked to pin (S-018) goes to the first free cell, from the first page on, with a new
     * page when they're all full. Already there: nothing changes.
     */
    fun addShortcut(layout: HomeLayout, key: ShortcutKey): HomeLayout {
        if (layout.items.any { it.key == key }) return layout
        val occupied = layout.items.mapNotNullTo(HashSet()) { it.place as? Place.Cell }
        var next = 0
        while (cellAt(next) in occupied) next++
        val cell = cellAt(next)
        return layout.copy(pageCount = maxOf(layout.pageCount, cell.page + 1), items = layout.items + HomeItem(key, cell))
    }

    /** Where "Move to page" puts an item: the page's first free cell, or its last cell when it's full. */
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
