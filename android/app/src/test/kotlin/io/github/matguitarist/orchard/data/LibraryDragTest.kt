package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** S-058: an app dragged out of the App Library lands on the Home Screen like any other. */
class LibraryDragTest {
    private fun app(name: String) = AppKey("$name/.Main", 0)
    private val a = app("a")
    private val b = app("b")
    private val x = app("x")
    private val start = HomeLayout(
        1,
        listOf(HomeItem(a, Place.Cell(0, 0, 0)), HomeItem(b, Place.Cell(0, 1, 0))),
        offHome = setOf(x),
    )

    @Test fun droppedOnACellItTakesItAndLeavesTheLibraryOnly() {
        val out = LayoutPlanner.move(start, x, Place.Cell(0, 1, 0))!!
        assertEquals(Place.Cell(0, 1, 0), out.placeOf(x))
        assertEquals(Place.Cell(0, 2, 0), out.placeOf(b))
        assertFalse(x in out.offHome)
        // Reloads keep it there.
        assertEquals(Place.Cell(0, 1, 0), LayoutPlanner.reconcile(out, listOf(a, b, x), setOf(0L)).placeOf(x))
    }

    @Test fun aHiddenAppDraggedOutIsShownAgain() {
        val hidden = LayoutPlanner.hide(start, x)
        val out = LayoutPlanner.move(hidden, x, Place.Dock(0))!!
        assertEquals(Place.Dock(0), out.placeOf(x))
        assertTrue(out.hidden.isEmpty())
        assertTrue(out.offHome.isEmpty())
    }

    @Test fun droppedOnAnAppItMakesAFolder() {
        val out = LayoutPlanner.mergeIntoFolder(start, x, a) { Category.Other }!!
        val folder = out.folderOf(x)!!
        assertEquals(listOf(a, x), out.folders.getValue(folder).apps)
        assertFalse(x in out.offHome)
    }

    @Test fun carriedWithAnotherBothLand() {
        val y = app("y")
        val out = LayoutPlanner.moveGroup(start.copy(offHome = setOf(x, y)), x, listOf(y), Place.Cell(0, 2, 0))!!
        assertEquals(Place.Cell(0, 2, 0), out.placeOf(x))
        assertEquals(Place.Cell(0, 3, 0), out.placeOf(y))
        assertTrue(out.offHome.isEmpty())
    }

    @Test fun aFullDockStillRefuses() {
        val dock = (0 until DOCK_SLOTS).map { HomeItem(app("d$it"), Place.Dock(it)) }
        assertNull(LayoutPlanner.move(start.copy(items = start.items + dock), x, Place.Dock(0)))
    }

    @Test fun addToHomeTakesTheFirstFreeCell() {
        val out = LayoutPlanner.addToHome(LayoutPlanner.hide(start, x), x)
        assertEquals(Place.Cell(0, 2, 0), out.placeOf(x))
        assertTrue(out.offHome.isEmpty())
        assertTrue(out.hidden.isEmpty())
        // Already there: nothing changes.
        assertEquals(out, LayoutPlanner.addToHome(out, x))
    }

    @Test fun aWidgetOrFolderNotPlacedIsStillRefused() {
        assertNull(LayoutPlanner.move(start, FolderKey(9), Place.Cell(0, 2, 0)))
    }
}
