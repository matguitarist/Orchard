package io.github.matguitarist.orchard.macrobenchmark

import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * S-005: frame time while swiping Home pages, with the glass frosted from Orchard's wallpaper copy and
 * with the tinted fallback. The budget is 8.3 ms a frame (120 Hz).
 */
@RunWith(AndroidJUnit4::class)
class PageSwipeBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun swipePagesFrosted() = swipePages(wallpaperAccess = true)

    @Test
    fun swipePagesTinted() = swipePages(wallpaperAccess = false)

    /** S-064: One UI's frosted panels and quicker springs. */
    @Test
    fun swipePagesOneUi() = swipePages(wallpaperAccess = true, style = "oneui")

    private fun swipePages(wallpaperAccess: Boolean, style: String = "ios") = rule.measureRepeated(
        packageName = TARGET,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        setupBlock = {
            // The glass is frosted only with All files access (WallpaperSource).
            device.executeShellCommand("appops set $TARGET MANAGE_EXTERNAL_STORAGE ${if (wallpaperAccess) "allow" else "default"}")
            startActivityAndWait { it.putExtra("io.github.matguitarist.orchard.BENCHMARK_STYLE", style) }
            Thread.sleep(1500) // the wallpaper copy and the icons load after the first frame
        },
    ) {
        repeat(3) { swipe(fromRight = true) }
        repeat(3) { swipe(fromRight = false) }
    }

    private fun MacrobenchmarkScope.swipe(fromRight: Boolean) {
        val w = device.displayWidth
        val y = device.displayHeight / 2
        val (from, to) = if (fromRight) (w * 0.85).toInt() to (w * 0.15).toInt() else (w * 0.15).toInt() to (w * 0.85).toInt()
        device.swipe(from, y, to, y, 12)
        Thread.sleep(700) // let the spring settle
    }

    private companion object {
        const val TARGET = "io.github.matguitarist.orchard.benchmark"
    }
}
