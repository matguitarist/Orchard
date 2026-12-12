package io.github.matguitarist.orchard.ui

import android.graphics.BitmapShader
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import io.github.matguitarist.orchard.system.GlassBlur
import io.github.matguitarist.orchard.data.GlassStrength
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
 * At its edges the glass bends the wallpaper like a lens and catches the light on its rim (S-036, GlassLens.kt).
 * Without the wallpaper copy, or when [frosted] is false (battery saver), it is a tinted platter.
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
    /** False when the parent already clips to [shape] (a widget's frame): one mask layer instead of two. */
    clip: Boolean = true,
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    val glass = frosted && wallpaper != null
    val light = LocalTiltLight.current
    val density = LocalDensity.current
    val strength = LocalGlassStrength.current
    val zoom = LocalWallpaperZoom.current
    val tint = GlassStrength.tintScale(strength)
    Box(
        modifier
            .onGloballyPositioned {
                origin = it.positionInRoot()
                rootSize = it.findRootCoordinates().size
            }
            // A rounded rectangle or capsule the GPU clips by itself; only continuous corners need the mask layer.
            .then(if (!clip) Modifier else if (shape is CornerBasedShape) Modifier.clip(shape) else Modifier.maskClip(shape)),
    ) {
        if (glass && rootSize != IntSize.Zero) {
            // Compose's blur radius as a Gaussian sigma, as BlurEffect converts it.
            val sigma = with(density) { blur.toPx() } * GlassStrength.blurScale(strength) * 0.57735f + 0.5f
            val frostedCopy by produceState(GlassBlur.cached(wallpaper, sigma), wallpaper, sigma) {
                value = GlassBlur.cached(wallpaper, sigma) ?: withContext(Dispatchers.Default) { GlassBlur.of(wallpaper, sigma) }
            }
            val copy = frostedCopy
            if (copy != null) {
                val lens = remember(copy) {
                    lensShader().apply {
                        setInputShader("wallpaper", BitmapShader(copy, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
                    }
                }
                val brush = remember(lens) { ShaderBrush(lens) }
                val rimWidth = with(density) { 1.6.dp.toPx() }
                Canvas(Modifier.matchParentSize()) {
                    val short = minOf(size.width, size.height)
                    val corner = lensCorner(shape, size, this)
                    val band = minOf(short * 0.32f, maxOf(corner, short * 0.18f) * 1.2f)
                    // The same crop as the full-screen wallpaper behind the pages.
                    val crop = wallpaperCrop(IntSize(wallpaper.width, wallpaper.height), rootSize, wallpaperX(), zoom.scale.value)
                    lens.setFloatUniform("origin", origin.x, origin.y)
                    lens.setFloatUniform("size", size.width, size.height)
                    lens.setFloatUniform("cropOrigin", crop.offset.x.toFloat(), crop.offset.y.toFloat())
                    lens.setFloatUniform("imageScale", copy.width.toFloat() / crop.size.width)
                    lens.setFloatUniform("radius", corner)
                    lens.setFloatUniform("band", band)
                    lens.setFloatUniform("depth", band * 0.55f)
                    lens.setFloatUniform("rimWidth", rimWidth)
                    lens.setFloatUniform("rimStrength", if (dark) 0.42f else 0.6f)
                    lens.setFloatUniform("light", light.x, light.y)
                    drawRect(brush)
                }
                Box(Modifier.matchParentSize().background((if (dark) DarkTint else LightTint).scaled(tint)))
            } else {
                Box(Modifier.matchParentSize().background((if (dark) DarkFallback else LightFallback).scaled(tint)))
                Box(Modifier.matchParentSize().border(1.dp, if (dark) DarkRim else LightRim, shape))
            }
        } else {
            Box(Modifier.matchParentSize().background((if (dark) DarkFallback else LightFallback).scaled(tint)))
            Box(Modifier.matchParentSize().border(1.dp, if (dark) DarkRim else LightRim, shape))
        }
    }
}

/** Where the wallpaper lands on screen: scaled to cover it, centered vertically, panned by [x] (0 left, 1 right). */
class Crop(val offset: IntOffset, val size: IntSize)

fun wallpaperCrop(image: IntSize, container: IntSize, x: Float = 0.5f, zoom: Float = 1f): Crop {
    // Zoomed about the screen's center (S-040): the bigger image is still centered, and panned by [x].
    val scale = maxOf(container.width.toFloat() / image.width, container.height.toFloat() / image.height) * zoom
    val w = (image.width * scale).toInt()
    val h = (image.height * scale).toInt()
    return Crop(IntOffset(((container.width - w) * x).toInt(), (container.height - h) / 2), IntSize(w, h))
}

/** Orchard's wallpaper copy, full screen, panned with the pages. */
@Composable
fun WallpaperCopy(wallpaper: ImageBitmap, wallpaperX: () -> Float, modifier: Modifier = Modifier) {
    val zoom = LocalWallpaperZoom.current
    Canvas(modifier) {
        val crop = wallpaperCrop(IntSize(wallpaper.width, wallpaper.height), IntSize(size.width.toInt(), size.height.toInt()), wallpaperX(), zoom.scale.value)
        // Bilinear: the copy is already the screen's height, so mipmaps (Medium) add nothing, and on a hardware
        // bitmap they cost a pass on every frame.
        drawImage(wallpaper, dstOffset = crop.offset, dstSize = crop.size, filterQuality = FilterQuality.Low)
    }
}

/** The tint at [scale] × its opacity, never so dark that the glass turns black. */
private fun Color.scaled(scale: Float): Color = copy(alpha = (alpha * scale).coerceAtMost(0.7f))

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
