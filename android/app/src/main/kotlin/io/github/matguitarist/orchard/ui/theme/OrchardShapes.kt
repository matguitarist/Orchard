package io.github.matguitarist.orchard.ui.theme

import io.github.matguitarist.androidlib.glass.ContinuousRoundedShape

/** Orchard's launcher-specific continuous-corner presets built on AndroidLib's [ContinuousRoundedShape]. */
object OrchardShapes {
    val Icon = ContinuousRoundedShape(HomeMetrics.ICON_CORNER_RATIO)
    val Dock = ContinuousRoundedShape(HomeMetrics.DOCK_CORNER / HomeMetrics.DOCK_HEIGHT)
}
