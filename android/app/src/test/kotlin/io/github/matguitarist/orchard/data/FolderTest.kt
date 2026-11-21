package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** S-012: folders made by dropping one app on another, and what happens when they shrink. */
class FolderTest {
    private fun app(name: String) = AppKey("$name/.Main", 0)
    private fun cell(i: Int, page: Int = 0) = Place.Cell(page, i % COLUMNS, i / COLUMNS)
    private val categories = mapOf("game1" to Category.Games, "game2" to Category.Games, "mail" to Category.Productivity)
    private fun categoryOf(app: AppKey) = categories[app.packageName] ?: Category.Other

    private fun layout(vararg names: String) = HomeLayout(1, names.mapIndexed { i, n -> HomeItem(app(n), cell(i)) })

    @Test fun droppingAnAppOnAnotherMakesAFolderInItsPlace() {
        val start = layout("game1", "mail", "game2")
        val merged = LayoutPlanner.mergeIntoFolder(start, app("game1"), app("game2"), ::categoryOf)!!
        // game1 leaves cell 0 empty and nothing else moves; the folder takes game2's place.
        val folderItem = merged.items.single { it.key is FolderKey }
        assertEquals(cell(2), folderItem.place)
        assertEquals(cell(1), merged.placeOf(app("mail")))
        val folder = merged.folders.getValue(folderItem.key as FolderKey)
        assertEquals(listOf(app("game2"), app("game1")), folder.apps)
        assertEquals(Category.Games, folder.category)
        assertNull(folder.name)
        assertNull(merged.placeOf(app("game1")))
    }

    @Test fun theTargetsCategoryNamesTheFolderUnlessItHasNone() {
        val start = layout("mail", "game1", "other")
        val onMail = LayoutPlanner.mergeIntoFolder(start, app("game1"), app("mail"), ::categoryOf)!!
        assertEquals(Category.Productivity, onMail.folders.values.single().category)
        val onOther = LayoutPlanner.mergeIntoFolder(start, app("game1"), app("other"), ::categoryOf)!!
        assertEquals(Category.Games, onOther.folders.values.single().category)
    }

    @Test fun droppingOnAFolderAddsTheAppAtTheEnd() {
        val start = layout("a", "b", "c")
        val folder = LayoutPlanner.mergeIntoFolder(start, app("a"), app("b"), ::categoryOf)!!
        val key = folder.folders.keys.single()
        val more = LayoutPlanner.mergeIntoFolder(folder, app("c"), key, ::categoryOf)!!
        assertEquals(listOf(app("b"), app("a"), app("c")), more.folders.getValue(key).apps)
        assertEquals(listOf<ItemKey>(key), more.items.map { it.key })
    }

    @Test fun anAppCantBeDroppedOnItselfOrItsOwnFolder() {
        val start = layout("a", "b")
        assertNull(LayoutPlanner.mergeIntoFolder(start, app("a"), app("a"), ::categoryOf))
        val folder = LayoutPlanner.mergeIntoFolder(start, app("a"), app("b"), ::categoryOf)!!
        assertNull(LayoutPlanner.mergeIntoFolder(folder, app("a"), folder.folders.keys.single(), ::categoryOf))
    }

    @Test fun aFolderLeftWithOneAppTurnsBackIntoThatApp() {
        val start = layout("a", "b", "c")
        val folder = LayoutPlanner.mergeIntoFolder(start, app("a"), app("b"), ::categoryOf)!!
        val place = folder.items.single { it.key is FolderKey }.place
        // Dragging one app out to the dock leaves b alone: b takes the folder's place.
        val out = LayoutPlanner.move(folder, app("a"), Place.Dock(0))!!
        assertTrue(out.folders.isEmpty())
        assertEquals(place, out.placeOf(app("b")))
        assertEquals(Place.Dock(0), out.placeOf(app("a")))
    }

    @Test fun removingFromHomeOrUninstallingAlsoDissolvesAFolderOfTwo() {
        val start = layout("a", "b", "c")
        val folder = LayoutPlanner.mergeIntoFolder(start, app("a"), app("b"), ::categoryOf)!!
        val place = folder.items.single { it.key is FolderKey }.place

        val removed = LayoutPlanner.removeFromHome(folder, app("a"))
        assertTrue(removed.folders.isEmpty())
        assertEquals(place, removed.placeOf(app("b")))
        assertTrue(app("a") in removed.offHome)

        val uninstalled = LayoutPlanner.reconcile(folder, listOf(app("b"), app("c")), setOf(0L))
        assertTrue(uninstalled.folders.isEmpty())
        assertEquals(place, uninstalled.placeOf(app("b")))
    }

    @Test fun appsInFoldersAreNotPlacedAgainOnReload() {
        val start = layout("a", "b", "c")
        val folder = LayoutPlanner.mergeIntoFolder(start, app("a"), app("b"), ::categoryOf)!!
        val reloaded = LayoutPlanner.reconcile(folder, listOf(app("a"), app("b"), app("c")), setOf(0L))
        assertEquals(folder, reloaded)
    }

    @Test fun reorderAndRename() {
        val start = layout("a", "b", "c")
        val two = LayoutPlanner.mergeIntoFolder(start, app("a"), app("b"), ::categoryOf)!!
        val key = two.folders.keys.single()
        val three = LayoutPlanner.mergeIntoFolder(two, app("c"), key, ::categoryOf)!!
        val reordered = LayoutPlanner.reorderInFolder(three, key, app("c"), 0)
        assertEquals(listOf(app("c"), app("b"), app("a")), reordered.folders.getValue(key).apps)

        val named = LayoutPlanner.renameFolder(reordered, key, "  Fun  ")
        assertEquals("Fun", named.folders.getValue(key).name)
        // S-014: an empty name falls back to the category's.
        assertNull(LayoutPlanner.renameFolder(named, key, "   ").folders.getValue(key).name)
    }
}
