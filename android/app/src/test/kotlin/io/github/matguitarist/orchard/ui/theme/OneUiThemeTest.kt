package io.github.matguitarist.orchard.ui.theme

import io.github.matguitarist.orchard.data.Grid
import io.github.matguitarist.orchard.data.HomeStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** S-060 and S-061: One UI is a theme of its own, and its page fits the screen. */
class OneUiThemeTest {
    private val pixel = OrchardTheme.OneUi.metrics(412f, 24f, Grid.Default, 892f, 48f)

    @Test fun eachStyleHasItsTheme() {
        assertEquals(OrchardTheme.Ios, OrchardTheme.of(HomeStyle.Ios))
        assertEquals(OrchardTheme.OneUi, OrchardTheme.of(HomeStyle.OneUi))
        assertEquals(HomeStyle.OneUi, HomeStyle.fromId("oneui"))
        assertEquals(HomeStyle.Ios, HomeStyle.fromId(null))
    }

    @Test fun oneUiHasNoDockPlatterAndOnlyDots() {
        val t = OrchardTheme.OneUi
        assertEquals(Material.None, t.material(Surface.Dock))
        assertEquals(Material.None, t.material(Surface.Pill))
        assertEquals(PageIndicator.Dots, t.pageIndicator)
        assertEquals(PageIndicator.SearchPill, OrchardTheme.Ios.pageIndicator)
    }

    @Test fun theGridIsCenteredAndTheDockLinesUpWithIt() {
        val right = 412f - (pixel.iconLeft(3).value + pixel.iconSize.value)
        assertEquals(pixel.sideMargin.value, right, 0.5f)
        // Each dock app sits in a grid column.
        repeat(4) { slot -> assertEquals(pixel.iconLeft(slot).value, pixel.dockIconLeft(slot, 4).value, 0.5f) }
        val five = OrchardTheme.OneUi.metrics(412f, 24f, Grid.FiveBySix, 892f, 48f)
        repeat(5) { slot -> assertEquals(five.iconLeft(slot).value, five.dockIconLeft(slot, 5).value, 0.5f) }
    }

    @Test fun sixRowsFitAboveTheDots() {
        val lastNameBottom = 48f + pixel.gridTopBelowSafeArea.value + pixel.iconTop(5).value + pixel.iconSize.value + pixel.labelGap.value + pixel.labelHeight.value
        val dotsTop = 892f - pixel.pillBottom.value - pixel.dotsHeight.value
        assertTrue("last name ends at $lastNameBottom, dots start at $dotsTop", lastNameBottom <= dotsTop)
        assertFalse(pixel.iconSize.value < 50f)
    }

    /** S-062: One UI's panels are frosted, its menus end in a row of icons, its alerts sit at the bottom. */
    @Test fun oneUiIsFrostedNotGlass() {
        val t = OrchardTheme.OneUi
        listOf(Surface.Menu, Surface.Folder, Surface.FolderPanel, Surface.Alert, Surface.Sheet).forEach { assertEquals(Material.Frosted, t.material(it)) }
        assertFalse(t.usesGlass)
        assertTrue(OrchardTheme.Ios.usesGlass)
        assertEquals(MenuLayout.ShortcutsThenIcons, t.menuLayout)
        assertEquals(AlertLayout.Bottom, t.alertLayout)
        assertTrue(t.folderColors)
        assertFalse(OrchardTheme.Ios.folderColors)
        assertEquals(AppsScreen.Apps, t.appsScreen)
        assertEquals(AppsScreen.Library, OrchardTheme.Ios.appsScreen)
    }

    /** S-064: One UI moves quicker than iOS, with less bounce. Remove animations swaps zooms for [ThemeMotion.fade] in either. */
    @Test fun oneUiSpringsAreStifferAndCalmer() {
        fun springs(m: ThemeMotion) = listOf(m.pageSettle, m.folderOpen, m.folderClose, m.itemMove, m.flightJoin, m.flightLand, m.flightReject, m.todaySettle, m.rubberBand, m.iconOutline)
        fun timings(m: ThemeMotion) = listOf(m.fade, m.iconRelease, m.pillMorph, m.fadeIn, m.fadeOut, m.quickFadeIn, m.quickFadeOut, m.slideIn, m.slideOut, m.scaleIn, m.scaleOut, m.crossfadeOut, m.groupFade, m.stackDots)
        assertEquals(ThemeMotion.OneUi, OrchardTheme.OneUi.motion)
        springs(ThemeMotion.OneUi).zip(springs(ThemeMotion.Ios)).forEach { (one, ios) ->
            assertTrue(one.stiffness >= ios.stiffness)
            assertTrue(one.dampingRatio >= ios.dampingRatio && one.dampingRatio <= 1f)
        }
        assertTrue(springs(ThemeMotion.OneUi).all { it.dampingRatio >= 0.75f })
        timings(ThemeMotion.OneUi).zip(timings(ThemeMotion.Ios)).forEach { (one, ios) -> assertTrue(one.millis <= ios.millis) }
        assertTrue(ThemeMotion.OneUi.fade.millis > 0)
    }
}
