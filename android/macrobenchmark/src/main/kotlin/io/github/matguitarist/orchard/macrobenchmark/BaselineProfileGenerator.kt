package io.github.matguitarist.orchard.macrobenchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Writes Orchard's baseline profile: the code of startup and of the moves people make most (page swipes,
 * the Today View, the App Library, Search), so Android compiles it ahead of time after each install.
 * Run with tools/baseline-profile.sh, which copies the result to app/src/main/baseline-prof.txt.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = TARGET, includeInStartupProfile = true) {
        device.executeShellCommand("appops set $TARGET MANAGE_EXTERNAL_STORAGE allow")
        pressHome()
        startActivityAndWait()
        Thread.sleep(1500) // the wallpaper copy and the icons load after the first frame
        swipe(fromRight = false) // the Today View
        swipe(fromRight = true)
        repeat(4) { swipe(fromRight = true) } // the pages, then the App Library
        repeat(4) { swipe(fromRight = false) }
        device.findObject(By.text("Search"))?.let { it.click(); Thread.sleep(800); device.pressBack(); Thread.sleep(500) }
    }

    private fun MacrobenchmarkScope.swipe(fromRight: Boolean) {
        val w = device.displayWidth
        val y = device.displayHeight / 2
        val (from, to) = if (fromRight) (w * 0.85).toInt() to (w * 0.15).toInt() else (w * 0.15).toInt() to (w * 0.85).toInt()
        device.swipe(from, y, to, y, 12)
        Thread.sleep(700)
    }

    private companion object {
        const val TARGET = "io.github.matguitarist.orchard.benchmark"
    }
}
