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
/** [color] is One UI's folder color (S-062); iOS ignores it. */
data class Folder(val apps: List<AppKey>, val category: Category, val name: String? = null, val color: FolderColor? = null)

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
    /** Settings › Home Screen Style (S-060). Only the look: the cells mean the same in every style. */
    val style: HomeStyle = HomeStyle.Ios,
) {
    /** Shown and hidden pages, as Edit Pages lists them. */
    val allPages: Int get() = pageCount + hiddenPages

    private val dockItems: List<HomeItem> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        items.filter { it.place is Place.Dock }.sortedBy { (it.place as Place.Dock).slot }
    }
    private val itemsByPage: Map<Int, List<HomeItem>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        items.filter { it.place is Place.Cell }.groupBy { (it.place as Place.Cell).page }
    }
    private val placeByKey: Map<ItemKey, Place> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        items.associate { it.key to it.place }
    }
    private val folderByApp: Map<AppKey, FolderKey> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        buildMap {
            for ((fKey, folder) in folders) {
                for (app in folder.apps) putIfAbsent(app, fKey)
            }
        }
    }
    private val homeAppsSet: Set<AppKey> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        buildSet {
            for (item in items) (item.key as? AppKey)?.let(::add)
            for (folder in folders.values) addAll(folder.apps)
        }
    }

    val dock: List<HomeItem> get() = dockItems
    fun page(index: Int): List<HomeItem> = itemsByPage[index].orEmpty()
    fun placeOf(key: ItemKey): Place? = placeByKey[key]

    /** The cells [key] covers across and down: its widget size, or one cell. */
    fun spanOf(key: ItemKey): Pair<Int, Int> = (key as? WidgetKey)?.let { widgets[it] }?.size?.let { it.columns to it.rows } ?: (1 to 1)

    /** The folder [app] is in, or null when it sits on a page or in the dock itself. */
    fun folderOf(app: AppKey): FolderKey? = folderByApp[app]

    /** Every app on the Home Screen, folders included. */
    val homeApps: Set<AppKey> get() = homeAppsSet

    companion object {
        val Empty = HomeLayout(1, emptyList())
    }
}

const val DOCK_SLOTS = 4

/** A folder shows its apps 9 to a page, 3 by 3 (S-013). */
const val FOLDER_PAGE = 9
