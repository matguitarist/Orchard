package io.github.matguitarist.orchard.ui.theme

import io.github.matguitarist.orchard.data.Grid
import io.github.matguitarist.orchard.data.HomeStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** S-065 and S-066: the Pixel and Nothing styles. */
class PixelNothingThemeTest {
    private fun metrics(theme: OrchardTheme, grid: Grid = Grid.Default) = theme.metrics(412f, 24f, grid, 892f, 48f)

    @Test fun eachStyleHasItsTheme() {
        assertEquals(OrchardTheme.Pixel, OrchardTheme.of(HomeStyle.Pixel))
        assertEquals(OrchardTheme.Nothing, OrchardTheme.of(HomeStyle.Nothing))
        assertEquals(HomeStyle.Pixel, HomeStyle.fromId("pixel"))
        assertEquals(HomeStyle.Nothing, HomeStyle.fromId("nothing"))
    }

    @Test fun pixelIsMaterialYouAndNothingIsSolid() {
        val pixel = OrchardTheme.Pixel
        val nothing = OrchardTheme.Nothing
        listOf(Surface.Menu, Surface.FolderPanel, Surface.Alert, Surface.SearchField).forEach {
            assertEquals(Material.Tonal, pixel.material(it))
            assertEquals(Material.Solid, nothing.material(it))
        }
        listOf(pixel, nothing).forEach { t ->
            assertEquals(Material.None, t.material(Surface.Dock))
            assertFalse(t.usesGlass)
            assertEquals(AppsScreen.Apps, t.appsScreen)
            assertEquals(AppsLayout.Scroll, t.appsLayout)
            assertEquals(AlertLayout.Dialog, t.alertLayout)
        }
        assertTrue(pixel.glance)
        assertEquals(PageIndicator.DotsWhileMoving, pixel.pageIndicator)
        assertEquals(PageIndicator.Dots, nothing.pageIndicator)
        assertFalse(nothing.glance)
        assertNull(pixel.iconFilter)
        assertNotNull(nothing.iconFilter)
        assertNotNull(nothing.dotAccent)
    }

    /** Six rows end above the page dots on a 412 × 892 dp Pixel 7 Pro, in both styles. */
    @Test fun sixRowsFitAboveTheDots() {
        listOf(OrchardTheme.Pixel, OrchardTheme.Nothing).forEach { t ->
            val m = metrics(t)
            val lastName = 48f + m.gridTopBelowSafeArea.value + m.rowPitch.value * 5 + m.iconSize.value + m.labelGap.value + m.labelHeight.value
            val dots = 892f - m.pillBottom.value - m.dotsHeight.value
            assertTrue("${t.style}: last name ends at $lastName, dots start at $dots", lastName <= dots)
        }
    }

    /** Pixel's dock sits above its search bar, and the dock's apps line up with the grid's columns. */
    @Test fun pixelDockSitsOnTheSearchBar() {
        val m = metrics(OrchardTheme.Pixel)
        val barTop = m.searchBarBottom.value + m.searchBarHeight.value
        assertTrue(m.dockIconBottom.value > barTop)
        assertEquals(m.dockIconPitch.value, m.columnPitch.value, 0.01f)
        assertEquals(0f, metrics(OrchardTheme.Nothing).searchBarHeight.value, 0f)
    }

    /** Five rows sit at the Pixel's own 112 apart; six share the room. */
    @Test fun pixelFiveRowsKeepThePixelsPitch() {
        assertEquals(112f, metrics(OrchardTheme.Pixel, Grid.FourByFive).rowPitch.value, 0.01f)
        assertTrue(metrics(OrchardTheme.Pixel).rowPitch.value < 112f)
    }

    @Test fun materialMotionIsCalm() {
        val m = ThemeMotion.Material
        listOf(m.pageSettle, m.folderOpen, m.folderClose, m.itemMove, m.flightReject).forEach { assertTrue(it.dampingRatio >= 0.75f) }
    }
}
