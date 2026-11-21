package io.github.matguitarist.orchard.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import io.github.matguitarist.orchard.data.IconShape

/** The Compose shape of an icon shape (S-028), for clips, glass and outlines drawn around icons. */
fun IconShape.composeShape(): Shape =
    if (continuous) ContinuousRoundedShape(corners[0])
    else RoundedCornerShape(corners[0] * 100f, corners[1] * 100f, corners[2] * 100f, corners[3] * 100f)

/** The icon shape Customize chose; everything shaped like an icon reads it. */
val LocalIconShape = staticCompositionLocalOf<Shape> { ContinuousRoundedShape.Icon }
