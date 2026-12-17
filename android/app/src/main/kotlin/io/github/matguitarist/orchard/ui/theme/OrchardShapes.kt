package io.github.matguitarist.orchard.ui.theme

import io.github.matguitarist.androidlib.glass.ContinuousRoundedShape
import androidx.compose.ui.unit.dp

/** iOS's continuous-corner presets, built on AndroidLib's [ContinuousRoundedShape]. Screens take them from the theme. */
object OrchardShapes {
    val Icon = ContinuousRoundedShape(MetricSpec.Ios.iconCornerRatio)
    /** One UI's rounder squircle, by eye from Samsung's published screens. */
    val OneUiIcon = ContinuousRoundedShape(MetricSpec.OneUi.iconCornerRatio)
    /** Pixel's and Nothing's round icons. */
    val Circle = androidx.compose.foundation.shape.CircleShape
    /** Material You's 28 dp panel corners, on a folder 333.5 pt wide. */
    val MaterialPanel = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)
    val Dock = ContinuousRoundedShape(MetricSpec.Ios.dockCorner / MetricSpec.Ios.dockHeight)
    /** A folder opened: 333.5 pt wide with 38 pt corners. */
    val FolderPanel = ContinuousRoundedShape(38f / 333.5f)
    /** An App Library category opened: 375 pt wide with 38 pt corners. */
    val LibraryPanel = ContinuousRoundedShape(38f / 375f)
}
