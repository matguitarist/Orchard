package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Locking an app keeps it in layout.locked across moves, hiding, and reloads, and drops it on uninstall. */
class AppLockTest {
    private fun app(name: String, serial: Long = 0) = AppKey("$name/.Main", serial)
    private val a = app("a")
    private val b = app("b")
    private val c = app("c")
    private val work = app("w", 10)
    private val start = HomeLayout(1, listOf(HomeItem(a, Place.Cell(0, 0, 0)), HomeItem(b, Place.Cell(0, 1, 0)), HomeItem(c, Place.Dock(0))))

    @Test fun lockingAndUnlockingTogglesTheApp() {
        val locked = LayoutPlanner.setLocked(start, b, true)
        assertEquals(setOf(b), locked.locked)
        assertTrue(b in locked.homeApps)
        val unlocked = LayoutPlanner.setLocked(locked, b, false)
        assertTrue(unlocked.locked.isEmpty())
    }

    @Test fun lockedAppStaysLockedAcrossReloadAndHiding() {
        val hiddenAndLocked = LayoutPlanner.hide(LayoutPlanner.setLocked(start, b, true), b)
        assertEquals(setOf(b), hiddenAndLocked.locked)
        val reloaded = LayoutPlanner.reconcile(hiddenAndLocked, listOf(a, b, c), setOf(0L))
        assertEquals(setOf(b), reloaded.locked)
    }

    @Test fun uninstalledLockedAppIsForgotten() {
        val locked = LayoutPlanner.setLocked(start, b, true)
        val reloaded = LayoutPlanner.reconcile(locked, listOf(a, c), setOf(0L))
        assertTrue(reloaded.locked.isEmpty())
    }

    @Test fun pausedProfileLockedAppStaysLocked() {
        val locked = LayoutPlanner.setLocked(start.copy(items = start.items + HomeItem(work, Place.Cell(0, 2, 0))), work, true)
        // Profile 10 isn't in readSerials (paused work profile): its lock is kept.
        val reloaded = LayoutPlanner.reconcile(locked, listOf(a, b, c), setOf(0L))
        assertTrue(work in reloaded.locked)
        assertFalse(a in reloaded.locked)
    }
}
