package io.github.matguitarist.orchard.ui.theme

import io.github.matguitarist.androidlib.glass.ContinuousRoundedShape

/** iOS's continuous-corner presets, built on AndroidLib's [ContinuousRoundedShape]. Screens take them from the theme. */
object OrchardShapes {
    val Icon = ContinuousRoundedShape(MetricSpec.Ios.iconCornerRatio)
    /** One UI's rounder squircle, by eye from Samsung's published screens. */
    val OneUiIcon = ContinuousRoundedShape(MetricSpec.OneUi.iconCornerRatio)
    val Dock = ContinuousRoundedShape(MetricSpec.Ios.dockCorner / MetricSpec.Ios.dockHeight)
    /** A folder opened: 333.5 pt wide with 38 pt corners. */
    val FolderPanel = ContinuousRoundedShape(38f / 333.5f)
    /** An App Library category opened: 375 pt wide with 38 pt corners. */
    val LibraryPanel = ContinuousRoundedShape(38f / 375f)
}
