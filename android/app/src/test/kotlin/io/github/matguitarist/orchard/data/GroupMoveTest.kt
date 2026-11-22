package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** S-057: several apps carried together. */
class GroupMoveTest {
    private fun app(name: String) = AppKey("$name/.Main", 0)
    private fun cell(page: Int, i: Int) = Place.Cell(page, i % COLUMNS, i / COLUMNS)

    private fun layout(vararg pages: List<String>, dock: List<String> = emptyList()) = HomeLayout(
        pages.size,
        pages.flatMapIndexed { p, names -> names.mapIndexedNotNull { i, n -> if (n.isEmpty()) null else HomeItem(app(n), cell(p, i)) } } +
            dock.mapIndexed { s, n -> HomeItem(app(n), Place.Dock(s)) },
    )

    private fun HomeLayout.picture(): List<List<String>> =
        (0 until pageCount).map { p ->
            val byIndex = page(p).associate { (it.place as Place.Cell).let { c -> c.y * COLUMNS + c.x } to (it.key as AppKey).packageName }
            val last = byIndex.keys.maxOrNull() ?: -1
            (0..last).map { byIndex[it] ?: "" }
        } + listOf(dock.map { (it.key as AppKey).packageName })

    @Test fun theOthersFollowTheLeadInTheOrderTheyJoined() {
        val start = layout(listOf("A", "B", "C", "", "", "", "", "", "D"))
        val moved = LayoutPlanner.moveGroup(start, app("A"), listOf(app("D"), app("B")), cell(0, 4))!!
        // A, B and D leave gaps; A lands on 4, then D and B after it, in the order they were tapped. C stays.
        assertEquals(listOf("", "", "C", "", "A", "D", "B"), moved.picture()[0])
    }

    @Test fun aTakenRunIsPushedOn() {
        val start = layout(listOf("A", "B", "C", "", "", "X", "Y"))
        val moved = LayoutPlanner.moveGroup(start, app("A"), listOf(app("B")), cell(0, 5))!!
        // A takes X's cell as a drop alone would (S-056): X steps back into the nearest gap. B takes the next
        // cell, Y's, and pushes Y on.
        assertEquals(listOf("", "", "C", "", "X", "A", "B", "Y"), moved.picture()[0])
    }

    @Test fun fromAnotherPageAndTheDock() {
        val start = layout(listOf("A"), listOf("B"), dock = listOf("P", "Q"))
        val moved = LayoutPlanner.moveGroup(start, app("B"), listOf(app("Q")), cell(0, 1))!!
        assertEquals(listOf("A", "B", "Q"), moved.picture()[0])
        assertEquals(listOf("P"), moved.picture().last())
    }

    @Test fun theLastCellOverflowsToTheNextPage() {
        val names = (1..CELLS_PER_PAGE).map { "N$it" }.toMutableList().apply { this[CELLS_PER_PAGE - 1] = "" }
        val start = layout(names, listOf("A", "B"))
        val moved = LayoutPlanner.moveGroup(start, app("A"), listOf(app("B")), cell(0, CELLS_PER_PAGE - 1))!!
        assertEquals(cell(0, CELLS_PER_PAGE - 1), moved.placeOf(app("A")))
        assertEquals(cell(1, 0), moved.placeOf(app("B")))
    }

    @Test fun intoTheDockWhenThereIsRoom() {
        val start = layout(listOf("A", "B"), dock = listOf("P", "Q"))
        val moved = LayoutPlanner.moveGroup(start, app("A"), listOf(app("B")), Place.Dock(1))!!
        assertEquals(listOf("P", "A", "B", "Q"), moved.picture().last())
        assertNull(LayoutPlanner.moveGroup(layout(listOf("A", "B"), dock = listOf("P", "Q", "R")), app("A"), listOf(app("B")), Place.Dock(0)))
    }

    @Test fun droppedOnAnAppTheyAllMakeOneFolder() {
        val start = layout(listOf("A", "B", "C", "D"))
        val merged = LayoutPlanner.mergeGroup(start, listOf(app("B"), app("D"), app("C")), app("A")) { Category.Other }!!
        val folder = merged.folderOf(app("A"))!!
        assertEquals(listOf(app("A"), app("B"), app("D"), app("C")), merged.folders.getValue(folder).apps)
        assertEquals(cell(0, 0), merged.placeOf(folder))
        assertEquals(1, merged.items.size)
    }

    @Test fun droppedOnAFolderTheyAllJoinIt() {
        val start = LayoutPlanner.mergeIntoFolder(layout(listOf("A", "B", "C", "D")), app("B"), app("A")) { Category.Other }!!
        val folder = start.folderOf(app("A"))!!
        val merged = LayoutPlanner.mergeGroup(start, listOf(app("C"), app("D")), folder) { Category.Other }!!
        assertEquals(listOf(app("A"), app("B"), app("C"), app("D")), merged.folders.getValue(folder).apps)
    }
}
