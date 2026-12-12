package io.github.matguitarist.orchard.data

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
    /** Apps that require biometrics (or screen lock) to open from Orchard. */
    val locked: Set<AppKey> = emptySet(),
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
