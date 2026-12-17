package io.github.matguitarist.orchard.ui.theme

import io.github.matguitarist.androidlib.glass.ContinuousRoundedShape

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import io.github.matguitarist.orchard.data.IconShape

/** The Compose shape of an icon shape (S-028), for clips, glass and outlines drawn around icons. */
fun IconShape.composeShape(): Shape =
    if (continuous) ContinuousRoundedShape(corners[0])
    else RoundedCornerShape(corners[0] * 100f, corners[1] * 100f, corners[2] * 100f, corners[3] * 100f)

/** The icon shape Customize chose; everything shaped like an icon reads it. */
val LocalIconShape = staticCompositionLocalOf<Shape> { OrchardShapes.Icon }

/**
 * What app icon images are clipped to: the shape, or nothing while an icon pack is on, whose icons keep the
 * shapes their designer drew (S-030). Orchard's own icons already come out in the shape.
 */
val LocalIconClip = staticCompositionLocalOf<Shape> { OrchardShapes.Icon }

/** Drawn over app icon images: the theme's [OrchardTheme.iconFilter] (Nothing's black and white, S-066). */
val LocalIconFilter = staticCompositionLocalOf<androidx.compose.ui.graphics.ColorFilter?> { null }

/**
 * Tinted's live preview (S-033): while a slider moves, icons drawn in [rendered] show [target] through a color
 * matrix. Snapshot state read only inside graphicsLayer, so a drag redraws layers without recomposing the screen.
 */
@androidx.compose.runtime.Stable
class TintPreview {
    var rendered by androidx.compose.runtime.mutableIntStateOf(io.github.matguitarist.orchard.data.IconStyle.DEFAULT_TINT)
    var target by androidx.compose.runtime.mutableStateOf<Int?>(null)
    var tinted by androidx.compose.runtime.mutableStateOf(false)
    private var cache: Triple<Int, Int, androidx.compose.ui.graphics.RenderEffect>? = null

    /** The matrix for now, or null when the icons already show the target. */
    fun effect(): androidx.compose.ui.graphics.RenderEffect? {
        val to = target ?: return null
        val from = rendered
        if (!tinted || to == from) return null
        cache?.let { if (it.first == from && it.second == to) return it.third }
        val matrix = io.github.matguitarist.orchard.data.TintMath.previewMatrix(from, to)
        val effect = android.graphics.RenderEffect.createColorFilterEffect(android.graphics.ColorMatrixColorFilter(matrix)).asComposeRenderEffect()
        cache = Triple(from, to, effect)
        return effect
    }
}

val LocalTintPreview = staticCompositionLocalOf { TintPreview() }

/** Large icons (S-034): Home and dock icons drawn this much bigger, without their names. */
val LocalLargeIcons = staticCompositionLocalOf { false }
const val LARGE_ICON_SCALE = 1.2f
