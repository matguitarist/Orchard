package io.github.matguitarist.orchard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * A frosted glass platter (the dock, S-005). It draws the part of Orchard's wallpaper copy that lies
 * under it, blurred and a little more saturated, under a light or dark tint and a thin rim.
 * Without the wallpaper copy, or when [frosted] is false (battery saver), it is a tinted platter.
 * The lensing at the edges comes in S-036.
 */
@Composable
fun GlassPlatter(
    wallpaper: ImageBitmap?,
    /** The wallpaper's pan, 0 to 1 (WallpaperScroll), read while drawing so swiping redraws without recomposing. */
    wallpaperX: () -> Float,
    frosted: Boolean,
    dark: Boolean,
    shape: Shape,
    blur: Dp,
    modifier: Modifier = Modifier,
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    val glass = frosted && wallpaper != null
    Box(
        modifier
            .onGloballyPositioned {
                origin = it.positionInRoot()
                rootSize = it.findRootCoordinates().size
            }
            .clip(shape),
    ) {
        if (glass && rootSize != IntSize.Zero) {
            val blurPx = with(LocalDensity.current) { blur.toPx() }
            Canvas(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        renderEffect = BlurEffect(blurPx, blurPx, TileMode.Clamp)
                        clip = true
                    },
            ) {
                // The same crop as the full-screen wallpaper behind the pages, shifted to this platter.
                val crop = wallpaperCrop(IntSize(wallpaper!!.width, wallpaper.height), rootSize, wallpaperX())
                drawImage(
                    wallpaper,
                    dstOffset = IntOffset((crop.offset.x - origin.x).toInt(), (crop.offset.y - origin.y).toInt()),
                    dstSize = crop.size,
                    colorFilter = Saturate,
                    filterQuality = FilterQuality.Low,
                )
            }
            Box(Modifier.matchParentSize().background(if (dark) DarkTint else LightTint))
        } else {
            Box(Modifier.matchParentSize().background(if (dark) DarkFallback else LightFallback))
        }
        Box(Modifier.matchParentSize().border(1.dp, if (dark) DarkRim else LightRim, shape))
    }
}

/** Where the wallpaper lands on screen: scaled to cover it, centered vertically, panned by [x] (0 left, 1 right). */
class Crop(val offset: IntOffset, val size: IntSize)

fun wallpaperCrop(image: IntSize, container: IntSize, x: Float = 0.5f): Crop {
    val scale = maxOf(container.width.toFloat() / image.width, container.height.toFloat() / image.height)
    val w = (image.width * scale).toInt()
    val h = (image.height * scale).toInt()
    return Crop(IntOffset(((container.width - w) * x).toInt(), (container.height - h) / 2), IntSize(w, h))
}

/** Orchard's wallpaper copy, full screen, panned with the pages. */
@Composable
fun WallpaperCopy(wallpaper: ImageBitmap, wallpaperX: () -> Float, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val crop = wallpaperCrop(IntSize(wallpaper.width, wallpaper.height), IntSize(size.width.toInt(), size.height.toInt()), wallpaperX())
        drawImage(wallpaper, dstOffset = crop.offset, dstSize = crop.size, filterQuality = FilterQuality.Medium)
    }
}

private val Saturate = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.4f) })
private val LightTint = Color.White.copy(alpha = 0.16f)
private val DarkTint = Color.Black.copy(alpha = 0.32f)
private val LightFallback = Color.White.copy(alpha = 0.28f)
private val DarkFallback = Color(0xFF1C1C1E).copy(alpha = 0.62f)
private val LightRim = Brush.linearGradient(
    listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.4f)),
)
private val DarkRim = Brush.linearGradient(
    listOf(Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.22f)),
)
