package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** S-006: the wallpaper offset steps match the page count. */
class WallpaperScrollTest {
    @Test fun eachPageIsOneStep() {
        assertEquals(0.5f, WallpaperScroll.step(3), 0f)
        assertEquals(listOf(0f, 0.5f, 1f), (0..2).map { WallpaperScroll.offset(it.toFloat(), 3) })
        val eight = (0..7).map { WallpaperScroll.offset(it.toFloat(), 8) }
        eight.zipWithNext().forEach { (a, b) -> assertEquals(WallpaperScroll.step(8), b - a, 1e-6f) }
    }

    @Test fun halfwayBetweenPagesIsHalfAStep() = assertEquals(0.25f, WallpaperScroll.offset(0.5f, 3), 1e-6f)

    @Test fun onePageStaysCentered() {
        assertEquals(0f, WallpaperScroll.step(1), 0f)
        assertEquals(0.5f, WallpaperScroll.offset(0f, 1), 0f)
    }

    @Test fun offTheWallpaperStaysCentered() {
        assertEquals(0.5f, WallpaperScroll.of(0f, 4, pan = false), 0f)
        assertEquals(0.5f, WallpaperScroll.of(3f, 4, pan = false), 0f)
    }

    @Test fun onItPansAcrossThePagesAndTheLibrary() {
        // Three pages and the App Library: four steps' worth of positions, 0 to 1.
        assertEquals(listOf(0f, 1f / 3, 2f / 3, 1f), (0..3).map { WallpaperScroll.of(it.toFloat(), 4, pan = true) })
    }

    @Test fun pullingPastAnEdgeDoesNotPanFurther() {
        assertEquals(0f, WallpaperScroll.offset(-0.3f, 3), 0f)
        assertEquals(1f, WallpaperScroll.offset(2.4f, 3), 0f)
    }
}
