package io.github.matguitarist.orchard.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.MotionDurationScale
import io.github.matguitarist.androidlib.shell.ReduceMotion
import io.github.matguitarist.androidlib.shell.rememberReduceMotion as rememberShellReduceMotion

/** Remove animations (S-039). The springs themselves are the theme's: ui/theme/ThemeMotion.kt. */
object Motion {
    /** Runs a fallback fade at normal speed even when Remove animations sets animator scale to 0 (S-039). */
    val Unscaled: MotionDurationScale = ReduceMotion.Unscaled

    /** Android's "Remove animations" (Accessibility) sets the animator scale to 0. */
    fun removed(scale: Float): Boolean = ReduceMotion.isRemoved(scale)
}

/** Whether "Remove animations" is on, kept current while the screen shows. */
@Composable
fun rememberReduceMotion(): Boolean = rememberShellReduceMotion()
