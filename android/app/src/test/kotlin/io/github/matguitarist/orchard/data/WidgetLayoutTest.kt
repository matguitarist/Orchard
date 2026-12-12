package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetLayoutTest {
    private fun app(i: Int) = AppKey("p$i/.A", 0)
    private fun cell(i: Int, page: Int = 0) = Place.Cell(page, i % COLUMNS, i / COLUMNS)
    private fun apps(n: Int) = (0 until n).map { HomeItem(app(it), cell(it)) }
    private fun widget(size: WidgetSize) = Widget(7, "com.example/.Provider", 0, size)

    @Test fun spansSnapToTheIosSizes() {
        assertEquals(WidgetSize.Small, WidgetSize.snap(1, 1))
        assertEquals(WidgetSize.Small, WidgetSize.snap(2, 2))
        assertEquals(WidgetSize.Medium, WidgetSize.snap(3, 1))
        assertEquals(WidgetSize.Medium, WidgetSize.snap(4, 2))
        assertEquals(WidgetSize.Large, WidgetSize.snap(2, 3))
        assertEquals(WidgetSize.Large, WidgetSize.snap(4, 4))
        assertEquals(WidgetSize.ExtraLarge, WidgetSize.snap(4, 5))
        assertEquals(WidgetSize.ExtraLarge, WidgetSize.snap(5, 8))
    }

    @Test fun sizesOfferedFollowHowItResizes() {
        assertEquals(listOf(WidgetSize.Small), WidgetSize.choices(2, 2, horizontal = false, vertical = false))
        assertEquals(WidgetSize.entries, WidgetSize.choices(1, 1, horizontal = true, vertical = true))
        assertEquals(listOf(WidgetSize.Small, WidgetSize.Medium), WidgetSize.choices(2, 1, horizontal = true, vertical = false))
        assertEquals(listOf(WidgetSize.Medium, WidgetSize.Large, WidgetSize.ExtraLarge), WidgetSize.choices(4, 2, horizontal = false, vertical = true))
    }

    @Test fun cellsRoundUp() {
        assertEquals(1, WidgetSize.cells(40f, 94f))
        assertEquals(2, WidgetSize.cells(110f, 94f))
        assertEquals(3, WidgetSize.cells(250f, 94f))
        // A hair over a whole number of cells still fits in it.
        assertEquals(2, WidgetSize.cells(190f, 94f))
    }

    @Test fun aWidgetGoesTopLeftAndPushesTheIconsOn() {
        val added = LayoutPlanner.addWidget(HomeLayout(1, apps(CELLS_PER_PAGE)), widget(WidgetSize.Small), 0)
        val key = added.widgets.keys.single()
        assertEquals(Place.Cell(0, 0, 0), added.placeOf(key))
        // The first apps take the two cells beside it on each of its rows, in order.
        assertEquals(cell(2), added.placeOf(app(0)))
        assertEquals(cell(3), added.placeOf(app(1)))
        assertEquals(cell(6), added.placeOf(app(2)))
        // The four it displaced start page 2, in order.
        assertEquals(2, added.pageCount)
        assertEquals((20 until 24).map { cell(it - 20, page = 1) }, (20 until 24).map { added.placeOf(app(it)) })
        assertTrue(LayoutPlanner.covered(added, 0).none { c -> added.page(0).any { it.key is AppKey && it.place == cell(c) } })
    }

    @Test fun anotherWidgetTakesTheNextSpotThatFits() {
        val one = LayoutPlanner.addWidget(HomeLayout(1, emptyList()), widget(WidgetSize.Small), 0)
        val two = LayoutPlanner.addWidget(one, widget(WidgetSize.Small), 0)
        val second = two.widgets.keys.maxBy { it.id }
        assertEquals(Place.Cell(0, 2, 0), two.placeOf(second))
        // An XL needs a whole page: the next one.
        val big = LayoutPlanner.addWidget(two, widget(WidgetSize.ExtraLarge), 0)
        assertEquals(Place.Cell(1, 0, 0), big.placeOf(big.widgets.keys.maxBy { it.id }))
    }

    @Test fun iconsGoAroundWidgets() {
        val layout = LayoutPlanner.addWidget(HomeLayout(1, apps(1)), widget(WidgetSize.Medium), 0)
        assertEquals(cell(8), layout.placeOf(app(0)))
        // Dropped on a covered cell, an app takes the first free one after it.
        val moved = LayoutPlanner.move(layout, app(0), cell(5))!!
        assertEquals(cell(8), moved.placeOf(app(0)))
        // A new app, the same.
        val pinned = LayoutPlanner.addShortcut(layout, ShortcutKey("x", "s", 0))
        assertEquals(cell(9), pinned.placeOf(ShortcutKey("x", "s", 0)))
        assertEquals(cell(9), LayoutPlanner.firstFreeCell(layout, 0))
    }

    @Test fun removingAnAppSlidesTheNextOnesBackAroundAWidget() {
        val layout = LayoutPlanner.addWidget(HomeLayout(1, apps(4)), widget(WidgetSize.Small), 0)
        // Apps sit at 2, 3, 6, 7.
        val out = LayoutPlanner.removeFromHome(layout, app(1))
        assertEquals(cell(3), out.placeOf(app(2)))
        assertEquals(cell(6), out.placeOf(app(3)))
    }

    @Test fun aWidgetMovesToCellsButNotOntoAnotherOrTheDock() {
        val one = LayoutPlanner.addWidget(HomeLayout(1, emptyList()), widget(WidgetSize.Small), 0)
        val two = LayoutPlanner.addWidget(one, widget(WidgetSize.Small), 0)
        val (a, b) = two.widgets.keys.sortedBy { it.id }
        assertNull(LayoutPlanner.move(two, a, Place.Dock(0)))
        assertNull(LayoutPlanner.move(two, a, Place.Cell(0, 2, 1)))
        // Column 1 rounds to the even column 2: below b.
        assertEquals(Place.Cell(0, 2, 2), LayoutPlanner.move(two, a, Place.Cell(0, 1, 2))?.placeOf(a))
        assertNull(LayoutPlanner.mergeIntoFolder(two, app(0).also { }, b) { Category.Other })
    }

    @Test fun resizingPushesTheIconsItNowCovers() {
        val layout = LayoutPlanner.addWidget(HomeLayout(1, apps(6)), widget(WidgetSize.Small), 0)
        val key = layout.widgets.keys.single()
        // Apps at 2, 3, 6, 7, 8, 9; Medium covers 0–7, so all six move on, in order.
        val medium = LayoutPlanner.resizeWidget(layout, key, WidgetSize.Medium)!!
        assertEquals(WidgetSize.Medium, medium.widgets.getValue(key).size)
        assertEquals((8 until 14).map { cell(it) }, (0 until 6).map { medium.placeOf(app(it)) })
        // Shrinking leaves the icons where they are.
        val small = LayoutPlanner.resizeWidget(medium, key, WidgetSize.Small)!!
        assertEquals((8 until 14).map { cell(it) }, (0 until 6).map { small.placeOf(app(it)) })
    }

    @Test fun resizingMovesInsideThePageAndNeverOntoAnotherWidget() {
        val one = LayoutPlanner.addWidget(HomeLayout(1, emptyList()), widget(WidgetSize.Small), 0)
        val two = LayoutPlanner.addWidget(one, widget(WidgetSize.Small), 0)
        val (a, b) = two.widgets.keys.sortedBy { it.id }
        // b sits at column 2, beside a: growing to Medium would cover a.
        assertNull(LayoutPlanner.resizeWidget(two, b, WidgetSize.Medium))
        // Moved to the bottom rows, a Large grows up from there and starts at column 0.
        val low = LayoutPlanner.move(two, b, Place.Cell(0, 2, 4))!!
        assertEquals(Place.Cell(0, 0, 2), LayoutPlanner.resizeWidget(low, b, WidgetSize.Large)?.placeOf(b))
        assertEquals(two, LayoutPlanner.resizeWidget(two, a, WidgetSize.Small))
    }

    @Test fun removingAWidgetDeletesItsIdFromTheHost() {
        val layout = LayoutPlanner.addWidget(HomeLayout(1, apps(2)), widget(WidgetSize.Small), 0)
        val key = layout.widgets.keys.single()
        val deleted = mutableListOf<Int>()
        val out = WidgetCleanup.remove(layout, key, WidgetIds { deleted += it })
        assertEquals(listOf(7), deleted)
        assertNull(out.placeOf(key))
        assertTrue(out.widgets.isEmpty())
        // Gone already: nothing more is deleted.
        assertEquals(out, WidgetCleanup.remove(out, key, WidgetIds { deleted += it }))
        assertEquals(1, deleted.size)
    }

    @Test fun idsNoWidgetUsesAreStale() {
        val layout = LayoutPlanner.addWidget(HomeLayout(1, emptyList()), widget(WidgetSize.Small), 0)
        assertEquals(listOf(3, 9), WidgetCleanup.stale(intArrayOf(3, 7, 9), layout))
    }

    @Test fun theClockHandsPointAtTheTime() {
        assertEquals(ClockHands(0f, 0f, 0f), ClockHands.at(0, 0, 0))
        assertEquals(ClockHands(90f, 0f, 0f), ClockHands.at(15, 0, 0))
        // 10:30: the hour hand halfway from 10 to 11, the minute hand on 6.
        assertEquals(315f, ClockHands.at(10, 30, 0).hour, 0.001f)
        assertEquals(180f, ClockHands.at(10, 30, 0).minute, 0.001f)
        assertEquals(270f, ClockHands.at(23, 59, 45).second, 0.001f)
    }

    @Test fun aBuiltInWidgetPlacesLikeAnyOtherAndFreesNoId() {
        val layout = LayoutPlanner.addWidget(HomeLayout(1, apps(1)), BuiltInWidget.Clock.widget(WidgetSize.Medium), 0)
        val key = layout.widgets.keys.single()
        assertEquals(Place.Cell(0, 0, 0), layout.placeOf(key))
        assertEquals(cell(8), layout.placeOf(app(0)))
        val deleted = mutableListOf<Int>()
        assertTrue(WidgetCleanup.remove(layout, key, WidgetIds { deleted += it }).widgets.isEmpty())
        assertTrue(deleted.isEmpty())
    }

    @Test fun aWidgetStacksOnlyOnOneOfItsSize() {
        val one = LayoutPlanner.addWidget(HomeLayout(1, emptyList()), Widget(1, "a/.P", 0, WidgetSize.Small), 0)
        val two = LayoutPlanner.addWidget(one, Widget(2, "b/.P", 0, WidgetSize.Small), 0)
        val three = LayoutPlanner.addWidget(two, Widget(3, "c/.P", 0, WidgetSize.Medium), 0)
        val (a, b, c) = three.widgets.keys.sortedBy { it.id }
        assertNull(LayoutPlanner.stackWidget(three, c, a))
        assertNull(LayoutPlanner.stackWidget(three, a, a))
        val stacked = LayoutPlanner.stackWidget(three, b, a)!!
        // The dropped one joins the stack and shows; its cells are free again.
        assertEquals(listOf(1, 2), stacked.widgets.getValue(a).members.map { it.appWidgetId })
        assertEquals(2, stacked.widgets.getValue(a).front.appWidgetId)
        assertNull(stacked.placeOf(b))
        assertTrue(b !in stacked.widgets)
        assertEquals(1, LayoutPlanner.showInStack(stacked, a, 0).widgets.getValue(a).front.appWidgetId)
    }

    @Test fun removeFromStackPutsTheShownWidgetOnThePage() {
        val one = LayoutPlanner.addWidget(HomeLayout(1, emptyList()), Widget(1, "a/.P", 0, WidgetSize.Small), 0)
        val two = LayoutPlanner.addWidget(one, Widget(2, "b/.P", 0, WidgetSize.Small), 0)
        val (a, b) = two.widgets.keys.sortedBy { it.id }
        val stacked = LayoutPlanner.showInStack(LayoutPlanner.stackWidget(two, b, a)!!, a, 0)
        val apart = LayoutPlanner.unstack(stacked, a)!!
        // Widget 1 showed: it leaves, and widget 2 stays where the stack was, alone.
        assertEquals(listOf(2), apart.widgets.getValue(a).members.map { it.appWidgetId })
        val out = apart.widgets.entries.single { it.key != a }
        assertEquals(1, out.value.appWidgetId)
        assertEquals(Place.Cell(0, 2, 0), apart.placeOf(out.key))
        assertNull(LayoutPlanner.unstack(apart, a))
    }

    @Test fun removingAStackFreesEveryIdItHolds() {
        val one = LayoutPlanner.addWidget(HomeLayout(1, emptyList()), Widget(1, "a/.P", 0, WidgetSize.Small), 0)
        val two = LayoutPlanner.addWidget(one, BuiltInWidget.Clock.widget(WidgetSize.Small), 0)
        val three = LayoutPlanner.addWidget(two, Widget(3, "c/.P", 0, WidgetSize.Small), 0)
        val (a, b, c) = three.widgets.keys.sortedBy { it.id }
        val stack = LayoutPlanner.stackWidget(LayoutPlanner.stackWidget(three, b, a)!!, c, a)!!
        assertEquals(listOf(9), WidgetCleanup.stale(intArrayOf(1, 3, 9), stack))
        val deleted = mutableListOf<Int>()
        assertTrue(WidgetCleanup.remove(stack, a, WidgetIds { deleted += it }).widgets.isEmpty())
        assertEquals(listOf(1, 3), deleted)
    }

    @Test fun reconcileAndRemoveKeepOrDropTheRecord() {
        val layout = LayoutPlanner.addWidget(HomeLayout(1, apps(2)), widget(WidgetSize.Small), 0)
        val key = layout.widgets.keys.single()
        val again = LayoutPlanner.reconcile(layout, listOf(app(0), app(1)), setOf(0L))
        assertEquals(layout.placeOf(key), again.placeOf(key))
        val gone = LayoutPlanner.removeWidget(layout, key)
        assertNull(gone.placeOf(key))
        assertTrue(gone.widgets.isEmpty())
    }

    @Test fun reorderAndRemoveMembersInEditStack() {
        val one = LayoutPlanner.addWidget(HomeLayout(1, emptyList()), Widget(1, "a/.P", 0, WidgetSize.Small), 0)
        val two = LayoutPlanner.addWidget(one, Widget(2, "b/.P", 0, WidgetSize.Small), 0)
        val three = LayoutPlanner.addWidget(two, Widget(3, "c/.P", 0, WidgetSize.Small), 0)
        val (a, b, c) = three.widgets.keys.sortedBy { it.id }
        val stacked = LayoutPlanner.stackWidget(LayoutPlanner.stackWidget(three, b, a)!!, c, a)!!
        assertEquals(listOf(1, 2, 3), stacked.widgets.getValue(a).members.map { it.appWidgetId })

        val reordered = LayoutPlanner.reorderStack(stacked, a, 2, 0)
        assertEquals(listOf(3, 1, 2), reordered.widgets.getValue(a).members.map { it.appWidgetId })
        assertEquals(3, reordered.widgets.getValue(a).front.appWidgetId)

        val (afterRemove, removed) = LayoutPlanner.removeFromStack(reordered, a, 1)
        assertEquals(1, removed?.appWidgetId)
        assertEquals(listOf(3, 2), afterRemove.widgets.getValue(a).members.map { it.appWidgetId })
    }
}
