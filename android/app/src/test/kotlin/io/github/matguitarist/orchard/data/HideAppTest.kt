package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** S-043: a hidden app is left out of the pages and the tiles. */
class HideAppTest {
    private fun app(name: String) = AppKey("$name/.Main", 0)
    private val a = app("a")
    private val b = app("b")
    private val c = app("c")
    private val start = HomeLayout(1, listOf(HomeItem(a, Place.Cell(0, 0, 0)), HomeItem(b, Place.Cell(0, 1, 0)), HomeItem(c, Place.Dock(0))))

    @Test fun hidingTakesItOffThePagesAndReloadsDontPutItBack() {
        val hidden = LayoutPlanner.hide(start, b)
        assertFalse(b in hidden.homeApps)
        assertEquals(setOf(b), hidden.hidden)
        val reloaded = LayoutPlanner.reconcile(hidden, listOf(a, b, c), setOf(0L))
        assertFalse(b in reloaded.homeApps)
        assertEquals(setOf(b), reloaded.hidden)
    }

    @Test fun hidingAnAppInAFolderTakesItOutOfTheFolder() {
        val folder = FolderKey(1)
        val layout = HomeLayout(
            1,
            listOf(HomeItem(folder, Place.Cell(0, 0, 0)), HomeItem(c, Place.Dock(0))),
            folders = mapOf(folder to Folder(listOf(a, b, app("d")), Category.Other)),
        )
        val hidden = LayoutPlanner.hide(layout, b)
        assertEquals(listOf(a, app("d")), hidden.folders[folder]?.apps)
    }

    @Test fun hidingAnAppOnlyInTheLibraryWorksToo() {
        val off = start.copy(offHome = setOf(app("x")))
        assertEquals(setOf(app("x")), LayoutPlanner.hide(off, app("x")).hidden)
    }

    @Test fun showingItAgainPutsItInTheLibraryNotOnThePages() {
        val shown = LayoutPlanner.unhide(LayoutPlanner.hide(start, b), b)
        assertTrue(shown.hidden.isEmpty())
        assertTrue(b in shown.offHome)
        assertFalse(b in LayoutPlanner.reconcile(shown, listOf(a, b, c), setOf(0L)).homeApps)
    }

    @Test fun anUninstalledHiddenAppIsForgotten() {
        val reloaded = LayoutPlanner.reconcile(LayoutPlanner.hide(start, b), listOf(a, c), setOf(0L))
        assertTrue(reloaded.hidden.isEmpty())
    }

    @Test fun hiddenAppsAreInNoTile() {
        val apps = listOf(LibraryApp(a, Category.Social, 0), LibraryApp(b, Category.Social, 0))
        val tiles = AppLibrary.tiles(apps, mapOf(b to LaunchStats(3, 10)), 100, hidden = setOf(b))
        assertEquals(listOf(LibraryTile(LibraryGroup.Of(Category.Social), listOf(a))), tiles)
    }
}
