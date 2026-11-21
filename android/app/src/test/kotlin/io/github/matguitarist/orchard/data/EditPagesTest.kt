package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditPagesTest {
    private fun app(n: Int) = AppKey("p$n/.A", 0)
    /** Three pages with one app each: app(0) on page 0, app(1) on page 1, app(2) on page 2. */
    private val three = HomeLayout(3, (0..2).map { HomeItem(app(it), Place.Cell(it, 0, 0)) })

    @Test fun hidingAPageKeepsItsLayoutAfterTheShownOnes() {
        val out = LayoutPlanner.arrangePages(three, listOf(0, 1, 2), shown = setOf(0, 2))
        assertEquals(2, out.pageCount)
        assertEquals(1, out.hiddenPages)
        assertEquals(Place.Cell(1, 0, 0), out.placeOf(app(2)))
        assertEquals(Place.Cell(2, 0, 0), out.placeOf(app(1)))
    }

    @Test fun checkingItAgainBringsItBack() {
        val hidden = LayoutPlanner.arrangePages(three, listOf(0, 1, 2), shown = setOf(0, 2))
        val back = LayoutPlanner.arrangePages(hidden, listOf(0, 2, 1), shown = setOf(0, 1, 2))
        assertEquals(3, back.pageCount)
        assertEquals(0, back.hiddenPages)
        assertEquals(Place.Cell(1, 0, 0), back.placeOf(app(1)))
    }

    @Test fun reorderingMovesWholePages() {
        val out = LayoutPlanner.arrangePages(three, listOf(2, 0, 1), shown = setOf(0, 1, 2))
        assertEquals(listOf(app(2), app(0), app(1)), (0..2).map { out.page(it).single().key })
    }

    @Test fun oneShownPageAlwaysStays() {
        val out = LayoutPlanner.arrangePages(three, listOf(1, 0, 2), shown = emptySet())
        assertEquals(1, out.pageCount)
        assertEquals(app(1), out.page(0).single().key)
    }

    @Test fun newAppsAndMovesStayOffHiddenPages() {
        val hidden = LayoutPlanner.arrangePages(three, listOf(0, 1, 2), shown = setOf(0))
        // Page 0 has a free cell: a new app goes there.
        val withNew = LayoutPlanner.reconcile(hidden, (0..3).map(::app), setOf(0))
        assertEquals(0, (withNew.placeOf(app(3)) as Place.Cell).page)
        assertEquals(2, withNew.hiddenPages)
        // Moving to a new page puts it before the hidden ones.
        val moved = LayoutPlanner.move(withNew, app(3), Place.Cell(1, 0, 0))!!
        assertEquals(2, moved.pageCount)
        assertEquals(Place.Cell(1, 0, 0), moved.placeOf(app(3)))
        assertEquals(setOf(2, 3), setOf(app(1), app(2)).map { (moved.placeOf(it) as Place.Cell).page }.toSet())
    }

    @Test fun compactDropsEmptyHiddenPagesToo() {
        val hidden = LayoutPlanner.arrangePages(three, listOf(0, 1, 2), shown = setOf(0))
        val emptied = hidden.copy(items = hidden.items.filter { it.key != app(1) })
        val out = LayoutPlanner.compact(emptied)
        assertEquals(1, out.pageCount)
        assertEquals(1, out.hiddenPages)
        assertTrue(out.page(1).any { it.key == app(2) })
    }
}
