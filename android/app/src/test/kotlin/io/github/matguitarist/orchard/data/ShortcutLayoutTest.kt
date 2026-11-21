package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutLayoutTest {
    private val maps = AppKey("com.google.android.apps.maps/.Maps", 0)
    private val mail = AppKey("com.google.android.gm/.Gmail", 0)
    private val home = ShortcutKey("com.google.android.apps.maps", "home", 0)

    @Test fun aPinnedShortcutTakesTheFirstFreeCell() {
        val layout = HomeLayout(1, listOf(HomeItem(maps, Place.Cell(0, 0, 0)), HomeItem(mail, Place.Cell(0, 2, 0))))
        val pinned = LayoutPlanner.addShortcut(layout, home)
        assertEquals(Place.Cell(0, 1, 0), pinned.placeOf(home))
        assertEquals(pinned, LayoutPlanner.addShortcut(pinned, home))
    }

    @Test fun aFullPageSendsItToANewOne() {
        val full = HomeLayout(1, (0 until CELLS_PER_PAGE).map { HomeItem(AppKey("p$it/.A", 0), Place.Cell(0, it % COLUMNS, it / COLUMNS)) })
        val pinned = LayoutPlanner.addShortcut(full, home)
        assertEquals(2, pinned.pageCount)
        assertEquals(Place.Cell(1, 0, 0), pinned.placeOf(home))
    }

    @Test fun reconcileKeepsItWhileItsAppIsInstalled() {
        val layout = LayoutPlanner.addShortcut(HomeLayout(1, listOf(HomeItem(maps, Place.Cell(0, 0, 0)))), home)
        assertEquals(layout.placeOf(home), LayoutPlanner.reconcile(layout, listOf(maps), setOf(0)).placeOf(home))
        // Its app gone: it goes too.
        assertNull(LayoutPlanner.reconcile(layout, listOf(mail), setOf(0)).placeOf(home))
        // Its profile not read (paused): it stays.
        assertTrue(LayoutPlanner.reconcile(layout, emptyList(), emptySet()).items.any { it.key == home })
    }

    @Test fun itMovesButMakesNoFolder() {
        val layout = LayoutPlanner.addShortcut(HomeLayout(1, listOf(HomeItem(maps, Place.Cell(0, 0, 0)))), home)
        assertEquals(Place.Dock(0), LayoutPlanner.move(layout, home, Place.Dock(0))?.placeOf(home))
        assertNull(LayoutPlanner.mergeIntoFolder(layout, maps, home) { Category.Travel })
    }

    @Test fun theInboxKeepsIdsWithBars() {
        val odd = ShortcutKey("com.example", "a|b", 10)
        assertEquals(odd, PinInbox.decode(PinInbox.encode(odd)))
    }
}
