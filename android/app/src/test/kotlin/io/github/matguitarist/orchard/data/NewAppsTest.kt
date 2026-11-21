package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NewAppsTest {
    private val maps = AppKey("com.google.android.apps.maps/.Maps", 0)
    private val mail = AppKey("com.google.android.gm/.Gmail", 0)
    private val saved = HomeLayout(1, listOf(HomeItem(maps, Place.Cell(0, 0, 0))))

    @Test fun appLibraryOnlyKeepsNewAppsOffThePages() {
        val out = LayoutPlanner.reconcile(saved, listOf(maps, mail), setOf(0), NewApps.AppLibraryOnly)
        assertEquals(listOf(maps), out.items.map { it.key })
        assertTrue(mail in out.offHome)
        // Still off the pages on the next read, whatever the setting is then.
        assertEquals(listOf(maps), LayoutPlanner.reconcile(out, listOf(maps, mail), setOf(0)).items.map { it.key })
    }

    @Test fun homeScreenPutsThemInTheFirstFreeCell() {
        val out = LayoutPlanner.reconcile(saved, listOf(maps, mail), setOf(0), NewApps.HomeScreen)
        assertEquals(Place.Cell(0, 1, 0), out.placeOf(mail))
    }

    @Test fun theFirstLaunchFillsThePagesEitherWay() {
        val out = LayoutPlanner.first(listOf(maps, mail), emptyList(), 0)
        assertEquals(2, out.items.size)
    }
}
