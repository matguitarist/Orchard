package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** S-003: the first layout, new installs, uninstalls and work apps. */
class HomeLayoutTest {
    private val me = 0L
    private val work = 10L
    private fun app(pkg: String, user: Long = me) = AppKey("$pkg/.Main", user)
    private fun apps(n: Int, prefix: String = "app") = (1..n).map { app("%s%03d".format(prefix, it)) }
    private fun HomeLayout.cellOf(key: AppKey) = items.single { it.key == key }.place

    // The owner's Pixel Launcher dock: Phone, Messages, Firefox, Camera.
    private val phone = app("com.google.android.dialer")
    private val messages = app("com.google.android.apps.messaging")
    private val firefox = app("org.mozilla.firefox")
    private val camera = app("com.google.android.GoogleCamera")
    private val dockPackages = listOf(phone, messages, firefox, camera).map { it.packageName }

    @Test fun firstLaunchPutsTheDockAppsInTheDockInTheirOrder() {
        val installed = listOf(camera, firefox) + apps(3) + listOf(messages, phone)
        val layout = LayoutPlanner.first(installed, dockPackages, me)
        assertEquals(listOf(phone, messages, firefox, camera), layout.dock.map { it.key })
        assertEquals(listOf(0, 1, 2, 3), layout.dock.map { (it.place as Place.Dock).slot })
    }

    @Test fun firstLaunchFillsThePagesInLabelOrderWithoutTheDockApps() {
        val others = apps(30)
        val layout = LayoutPlanner.first(listOf(phone) + others, dockPackages, me)
        assertEquals(2, layout.pageCount)
        assertEquals(24, layout.page(0).size)
        assertEquals(Place.Cell(0, 0, 0), layout.cellOf(others[0]))
        assertEquals(Place.Cell(0, 1, 0), layout.cellOf(others[1]))
        assertEquals(Place.Cell(0, 0, 1), layout.cellOf(others[4]))
        assertEquals(Place.Cell(0, 3, 5), layout.cellOf(others[23]))
        assertEquals(Place.Cell(1, 0, 0), layout.cellOf(others[24]))
        assertTrue(layout.page(0).none { it.key == phone } && layout.page(1).none { it.key == phone })
    }

    @Test fun aMissingDefaultLeavesAShorterDock() {
        val layout = LayoutPlanner.first(listOf(phone, camera), dockPackages, me)
        assertEquals(listOf(phone, camera), layout.dock.map { it.key })
    }

    @Test fun theDockTakesThePersonalCopyOfADualApp() {
        val workPhone = app(phone.packageName, work)
        val layout = LayoutPlanner.first(listOf(workPhone, phone), dockPackages, me)
        assertEquals(listOf(phone), layout.dock.map { it.key })
        assertTrue(layout.cellOf(workPhone) is Place.Cell)
    }

    @Test fun noAppsStillMakesOnePage() {
        val layout = LayoutPlanner.first(emptyList(), dockPackages, me)
        assertEquals(1, layout.pageCount)
        assertTrue(layout.items.isEmpty())
    }

    @Test fun aNewInstallGoesToTheFirstFreeCell() {
        val start = LayoutPlanner.first(apps(26), emptyList(), me)
        // A hole on page one, at the third cell.
        val holed = start.copy(items = start.items.filterNot { it.key == apps(26)[2] })
        val newApp = app("zzz.new")
        val layout = LayoutPlanner.reconcile(holed, apps(26).filterNot { it == apps(26)[2] } + newApp, setOf(me))
        assertEquals(Place.Cell(0, 2, 0), layout.cellOf(newApp))
        assertEquals(start.items.filterNot { it.key == apps(26)[2] }, layout.items.filterNot { it.key == newApp })
    }

    @Test fun aNewInstallOnFullPagesStartsANewPage() {
        val start = LayoutPlanner.first(apps(24), emptyList(), me)
        val newApp = app("aaa.new") // sorts first, but placed apps don't move
        val layout = LayoutPlanner.reconcile(start, listOf(newApp) + apps(24), setOf(me))
        assertEquals(2, layout.pageCount)
        assertEquals(Place.Cell(1, 0, 0), layout.cellOf(newApp))
        assertEquals(Place.Cell(0, 0, 0), layout.cellOf(apps(24)[0]))
    }

    @Test fun anUninstalledAppDisappears() {
        val start = LayoutPlanner.first(listOf(phone) + apps(5), dockPackages, me)
        val layout = LayoutPlanner.reconcile(start, apps(5).drop(1), setOf(me))
        assertFalse(layout.items.any { it.key == phone || it.key == apps(5)[0] })
        // The others keep their cells: no reflow.
        assertEquals(Place.Cell(0, 1, 0), layout.cellOf(apps(5)[1]))
    }

    @Test fun aPageLeftEmptyIsRemoved() {
        val start = LayoutPlanner.first(apps(25), emptyList(), me)
        val layout = LayoutPlanner.reconcile(start, apps(24).drop(1) + apps(25).last(), setOf(me))
        // Page 2 kept its one app; page 1 still has 23. Now remove everything on page 1.
        val onlyLast = LayoutPlanner.reconcile(layout, listOf(apps(25).last()), setOf(me))
        assertEquals(1, onlyLast.pageCount)
        assertEquals(Place.Cell(0, 0, 0), onlyLast.cellOf(apps(25).last()))
    }

    @Test fun appsOfAPausedWorkProfileKeepTheirPlace() {
        val workChat = app("com.google.android.apps.dynamite", work)
        val start = LayoutPlanner.first(apps(2) + workChat, emptyList(), me)
        // The work profile is paused: only the personal profile was read.
        val layout = LayoutPlanner.reconcile(start, apps(2), setOf(me))
        assertEquals(start, layout)
    }

    @Test fun aWorkAppIsItsOwnItemBesideItsPersonalTwin() {
        val personal = app("com.google.android.gm")
        val workTwin = app("com.google.android.gm", work)
        val layout = LayoutPlanner.first(listOf(personal, workTwin), emptyList(), me)
        assertEquals(2, layout.items.size)
        assertEquals(Place.Cell(0, 1, 0), layout.cellOf(workTwin))
        // Uninstalling the work copy leaves the personal one.
        val after = LayoutPlanner.reconcile(layout, listOf(personal), setOf(me, work))
        assertEquals(listOf(personal), after.items.map { it.key })
    }

    @Test fun reconcilingAnUpToDateLayoutChangesNothing() {
        val installed = listOf(phone, messages) + apps(40)
        val start = LayoutPlanner.first(installed, dockPackages, me)
        assertEquals(start, LayoutPlanner.reconcile(start, installed, setOf(me)))
    }
}
