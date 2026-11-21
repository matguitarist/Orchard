package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** S-007: moving apps in edit mode, iOS style. */
class MoveTest {
    private fun app(name: String) = AppKey("$name/.Main", 0)
    private fun cell(page: Int, i: Int) = Place.Cell(page, i % COLUMNS, i / COLUMNS)

    /** A layout from a picture: each page is a list of names, "" for an empty cell; then the dock. */
    private fun layout(vararg pages: List<String>, dock: List<String> = emptyList()) = HomeLayout(
        pages.size,
        pages.flatMapIndexed { p, names -> names.mapIndexedNotNull { i, n -> if (n.isEmpty()) null else HomeItem(app(n), cell(p, i)) } } +
            dock.mapIndexed { s, n -> HomeItem(app(n), Place.Dock(s)) },
    )

    /** The picture of a layout: each page as names by cell index, trailing gaps dropped; then the dock. */
    private fun HomeLayout.picture(): List<List<String>> =
        (0 until pageCount).map { p ->
            val byIndex = page(p).associate { (it.place as Place.Cell).let { c -> c.y * COLUMNS + c.x } to (it.key as AppKey).packageName }
            val last = byIndex.keys.maxOrNull() ?: -1
            (0..last).map { byIndex[it] ?: "" }
        } + listOf(dock.map { (it.key as AppKey).packageName })

    private fun full(prefix: String) = (1..CELLS_PER_PAGE).map { "$prefix$it" }

    @Test fun dropOnAnEmptyCellLeavesTheOthers() {
        val start = layout(listOf("A", "B", "", "", "", "C"))
        val moved = LayoutPlanner.move(start, app("A"), cell(0, 3))!!
        // A leaves a gap and lands on the free cell 3: nothing else moves.
        assertEquals(listOf(listOf("", "B", "", "A", "", "C"), emptyList<String>()), moved.picture())
    }

    @Test fun makingAFolderMovesNothingElse() {
        val start = layout(listOf("A", "B", "C", "D", "E"))
        val merged = LayoutPlanner.mergeIntoFolder(start, app("D"), app("A")) { Category.Other }!!
        // D joins A's folder in A's cell; its own cell stays empty and E stays put.
        assertEquals(cell(0, 4), merged.placeOf(app("E")))
        assertEquals(cell(0, 1), merged.placeOf(app("B")))
        assertEquals(null, merged.items.firstOrNull { it.place == cell(0, 3) })
    }

    @Test fun aGapFarAwayIsLeftAlone() {
        val start = layout(listOf("A", "B", "C", "", "D", "E"))
        val moved = LayoutPlanner.move(start, app("E"), cell(0, 1))!!
        // E takes B's cell; B and C shift into the nearest gap, at 3; D, past it, stays.
        assertEquals(listOf("A", "E", "B", "C", "D"), moved.picture()[0])
    }

    @Test fun anotherPageStillPushesToTheFirstGap() {
        val start = layout(listOf("A", "B", "", "C"), listOf("X"))
        val moved = LayoutPlanner.move(start, app("X"), cell(0, 0))!!
        assertEquals(listOf("X", "A", "B", "C"), moved.picture()[0])
    }

    @Test fun dropOnATakenCellPushesTheRunForward() {
        val start = layout(listOf("A", "B", "C", "D", "", "E"))
        val moved = LayoutPlanner.move(start, app("A"), cell(0, 2))!!
        assertEquals(listOf("B", "C", "A", "D", "", "E"), moved.picture()[0])
    }

    @Test fun movingBackwardOnAPage() {
        val start = layout(listOf("A", "B", "C", "D"))
        val moved = LayoutPlanner.move(start, app("D"), cell(0, 0))!!
        assertEquals(listOf("D", "A", "B", "C"), moved.picture()[0])
    }

    @Test fun aFullPagePushesItsLastAppToTheNextPage() {
        val start = layout(full("p"), listOf("q1", "q2"), dock = listOf("X"))
        val moved = LayoutPlanner.move(start, app("X"), cell(0, 0))!!
        assertEquals(listOf("X") + full("p").dropLast(1), moved.picture()[0])
        assertEquals(listOf("p24", "q1", "q2"), moved.picture()[1])
        assertEquals(emptyList<String>(), moved.picture()[2])
    }

    @Test fun aFullLastPageMakesANewPage() {
        val start = layout(full("p"), dock = listOf("X"))
        val moved = LayoutPlanner.move(start, app("X"), cell(0, 5))!!
        assertEquals(2, moved.pageCount)
        assertEquals(listOf("p24"), moved.picture()[1])
    }

    @Test fun droppingOnANewPageMakesIt() {
        val start = layout(listOf("A", "B"))
        val moved = LayoutPlanner.move(start, app("B"), cell(1, 0))!!
        assertEquals(listOf(listOf("A"), listOf("B"), emptyList()), moved.picture())
    }

    @Test fun intoTheDockAtASlot() {
        val start = layout(listOf("A"), dock = listOf("X", "Y"))
        val moved = LayoutPlanner.move(start, app("A"), Place.Dock(1))!!
        assertEquals(listOf("X", "A", "Y"), moved.picture().last())
        assertEquals(emptyList<String>(), moved.picture()[0])
    }

    @Test fun aFullDockRefusesTheDrop() {
        val start = layout(listOf("A"), dock = listOf("W", "X", "Y", "Z"))
        assertNull(LayoutPlanner.move(start, app("A"), Place.Dock(2)))
    }

    @Test fun reorderingAFullDockIsFine() {
        val start = layout(listOf("A"), dock = listOf("W", "X", "Y", "Z"))
        val moved = LayoutPlanner.move(start, app("W"), Place.Dock(3))!!
        assertEquals(listOf("X", "Y", "Z", "W"), moved.picture().last())
    }

    @Test fun outOfTheDockClosesItUp() {
        val start = layout(listOf("A"), dock = listOf("W", "X", "Y"))
        val moved = LayoutPlanner.move(start, app("W"), cell(0, 1))!!
        assertEquals(listOf("X", "Y"), moved.picture().last())
        assertEquals(listOf(0, 1), moved.dock.map { (it.place as Place.Dock).slot })
        assertEquals(listOf("A", "W"), moved.picture()[0])
    }

    @Test fun emptyPagesStayUntilEditModeEnds() {
        val start = layout(listOf("A"), listOf("B"))
        val moved = LayoutPlanner.move(start, app("B"), cell(0, 1))!!
        assertEquals(2, moved.pageCount)
        val done = LayoutPlanner.compact(moved)
        assertEquals(1, done.pageCount)
        assertEquals(listOf(listOf("A", "B"), emptyList()), done.picture())
    }

    @Test fun removeFromHomeKeepsTheAppOffThePages() {
        val start = layout(listOf("A", "B", "C"))
        val removed = LayoutPlanner.removeFromHome(start, app("B"))
        assertEquals(listOf(listOf("A", "C"), emptyList()), removed.picture())
        // Still installed: the next load must not put it back.
        val reloaded = LayoutPlanner.reconcile(removed, listOf(app("A"), app("B"), app("C")), setOf(0L))
        assertEquals(removed, reloaded)
        assertEquals(setOf(app("B")), reloaded.offHome)
    }

    @Test fun uninstallingARemovedAppForgetsIt() {
        val removed = LayoutPlanner.removeFromHome(layout(listOf("A", "B")), app("B"))
        val reloaded = LayoutPlanner.reconcile(removed, listOf(app("A")), setOf(0L))
        assertEquals(emptySet<AppKey>(), reloaded.offHome)
    }

    @Test fun editsKeepTheRemovedApps() {
        val removed = LayoutPlanner.removeFromHome(layout(listOf("A", "B", "C")), app("B"))
        val moved = LayoutPlanner.move(removed, app("C"), cell(0, 0))!!
        assertEquals(setOf(app("B")), LayoutPlanner.compact(moved).offHome)
    }

    @Test fun droppingInPlaceChangesNothing() {
        val start = layout(listOf("A", "B"))
        assertEquals(start, LayoutPlanner.move(start, app("B"), cell(0, 1)))
    }
}
