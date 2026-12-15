package io.github.matguitarist.orchard.ui

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.MotionDurationScale
import io.github.matguitarist.androidlib.shell.ReduceMotion
import io.github.matguitarist.androidlib.shell.rememberReduceMotion as rememberShellReduceMotion

/**
 * Orchard's springs (S-038), matched to the iOS 27 simulator with tools/ios-motion.sh and tools/motion-timings.py,
 * then checked against adb screenrecord on the Pixel. "90 %" is when the screen is nine tenths of the way to
 * where it settles. Measured 2026-11-21:
 * - page settle after a swipe: iOS ~265 ms to 90 %, Orchard was ~305 ms
 * - folder open: iOS ~400 ms to 90 %, with a slight overshoot; Orchard was 201 ms
 * - folder close: iOS ~253 ms to 90 %; Orchard was 141 ms
 * Stiffness scales with 1 / time², so each one is the old stiffness × (old time ÷ iOS time)².
 */
object Motion {
    /** A Home page settling after a swipe. */
    val pageSettle: SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = 420f)

    /** A folder growing out of its icon, with the small overshoot iOS has. */
    val folderOpen: SpringSpec<Float> = spring(dampingRatio = 0.82f, stiffness = 90f)

    /** A folder shrinking back into its icon. */
    val folderClose: SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = 170f)

    /** What replaces a zoom when Remove animations is on (S-039), as iOS's Reduce Motion crossfades. */
    val fade: TweenSpec<Float> = tween(200)

    /** Runs a fallback fade at normal speed even when Remove animations sets animator scale to 0 (S-039). */
    val Unscaled: MotionDurationScale = ReduceMotion.Unscaled

    /** Android's "Remove animations" (Accessibility) sets the animator scale to 0. */
    fun removed(scale: Float): Boolean = ReduceMotion.isRemoved(scale)
}

/** Whether "Remove animations" is on, kept current while the screen shows. */
@Composable
fun rememberReduceMotion(): Boolean = rememberShellReduceMotion()
