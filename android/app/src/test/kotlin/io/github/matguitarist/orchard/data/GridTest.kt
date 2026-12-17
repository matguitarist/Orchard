package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GridTest {
    private fun app(i: Int) = AppKey("p$i/.A", 0)
    private fun apps(n: Int, grid: Grid = Grid.Default) = HomeLayout((n + grid.cells - 1) / grid.cells, (0 until n).map { HomeItem(app(it), grid.cellAt(it)) }, grid = grid)

    @Test fun theDefaultIsFourBySix() {
        assertEquals(Grid.FourBySix, Grid.fromId(null))
        assertEquals(CELLS_PER_PAGE, Grid.Default.cells)
    }

    @Test fun widerKeepsEveryIconInItsCell() {
        val before = apps(30)
        val after = LayoutPlanner.regrid(before, Grid.FiveBySeven)
        assertEquals(before.items.toSet(), after.items.toSet())
        assertEquals(2, after.pageCount)
        assertEquals(Grid.FiveBySeven, after.grid)
    }

    @Test fun gapsStay() {
        val before = HomeLayout(1, listOf(HomeItem(app(0), Place.Cell(0, 0, 4)), HomeItem(app(1), Place.Cell(0, 3, 5))))
        assertEquals(before.items.toSet(), LayoutPlanner.regrid(before, Grid.FiveBySix).items.toSet())
    }

    @Test fun narrowerMovesWhatNoLongerFitsToTheNextPage() {
        val before = apps(35, Grid.FiveBySeven)
        val after = LayoutPlanner.regrid(before, Grid.FourBySix)
        assertEquals(2, after.pageCount)
        assertEquals(35, after.items.size)
        // The fifth column and the seventh row move on, in reading order.
        assertEquals(Place.Cell(0, 0, 1), after.placeOf(app(5)))
        assertEquals(Place.Cell(1, 0, 0), after.placeOf(app(4)))
        assertEquals(Place.Cell(1, 1, 0), after.placeOf(app(9)))
    }

    @Test fun anIconOutsideTheGridTakesTheFreeCellAfterTheOneBefore() {
        val before = HomeLayout(1, listOf(HomeItem(app(0), Place.Cell(0, 3, 0)), HomeItem(app(1), Place.Cell(0, 4, 0))), grid = Grid.FiveBySix)
        val after = LayoutPlanner.regrid(before, Grid.FourBySix)
        assertEquals(Place.Cell(0, 0, 1), after.placeOf(app(1)))
    }

    @Test fun aWidgetKeepsItsCornerAndIconsKeepTheirs() {
        val w = WidgetKey(1)
        val widget = Widget(1, "p/.W", 0, WidgetSize.Medium)
        val before = HomeLayout(1, listOf(HomeItem(w, Place.Cell(0, 0, 0))) + (0 until 4).map { HomeItem(app(it), Place.Cell(0, it, 4)) }, widgets = mapOf(w to widget))
        val after = LayoutPlanner.regrid(before, Grid.FiveBySeven)
        assertEquals(before.items.toSet(), after.items.toSet())
    }

    @Test fun hiddenPagesStayHidden() {
        val before = apps(48).copy(pageCount = 1, hiddenPages = 1)
        val after = LayoutPlanner.regrid(before, Grid.FourBySeven)
        assertEquals(1, after.pageCount)
        assertEquals(1, after.hiddenPages)
        assertTrue(after.items.all { (it.place as Place.Cell).page == (before.placeOf(it.key) as Place.Cell).page })
    }

    /** S-065: going to the Pixel's 4 × 5 keeps every app, in the same order. */
    @Test fun fourByFiveKeepsEveryApp() {
        val before = apps(30)
        val after = LayoutPlanner.regrid(before, Grid.FourByFive)
        assertEquals(Grid.FourByFive, after.grid)
        assertEquals(before.items.map { it.key }, after.items.sortedBy { (it.place as Place.Cell).let { c -> c.page * 100 + c.y * 10 + c.x } }.map { it.key })
        assertEquals(Grid.FourByFive, Grid.fromId("4x5"))
    }
}
