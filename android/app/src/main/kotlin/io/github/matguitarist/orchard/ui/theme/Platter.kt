package io.github.matguitarist.orchard.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.matguitarist.androidlib.glass.GlassBlur
import io.github.matguitarist.androidlib.glass.GlassPlatter
import io.github.matguitarist.androidlib.glass.LocalWallpaperZoom
import io.github.matguitarist.androidlib.glass.wallpaperCrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The background of a [surface], in the material the theme gives it (S-059). Every dock, menu, panel and widget
 * background goes through here rather than drawing glass itself. [tint] colors it (One UI's folder colors, S-062).
 */
@Composable
fun Platter(
    surface: Surface,
    wallpaper: ImageBitmap?,
    wallpaperX: () -> Float,
    frosted: Boolean,
    dark: Boolean,
    shape: Shape,
    blur: Dp,
    modifier: Modifier = Modifier,
    clip: Boolean = true,
    tint: Color? = null,
) {
    when (LocalOrchardTheme.current.material(surface)) {
        Material.LiquidGlass -> if (tint == null) GlassPlatter(wallpaper, wallpaperX, frosted, dark, shape, blur, modifier, clip) else Box(modifier) {
            GlassPlatter(wallpaper, wallpaperX, frosted, dark, shape, blur, Modifier.matchParentSize(), clip)
            Box(Modifier.matchParentSize().then(if (clip) Modifier.clip(shape) else Modifier).background(tint.copy(alpha = 0.55f)))
        }
        Material.Frosted -> FrostedPlatter(wallpaper, wallpaperX, frosted, dark, shape, blur, modifier, clip, tint)
        // Nothing drawn, but the space is kept, so what sits on it stays where it was.
        Material.None -> Box(modifier)
    }
}

/**
 * One UI's panel: the wallpaper behind it, blurred more than iOS's glass and with no rim or lensing, under a milky
 * tint. Without the wallpaper (no access, battery saver) it is the tint alone, a little denser.
 */
@Composable
private fun FrostedPlatter(
    wallpaper: ImageBitmap?,
    wallpaperX: () -> Float,
    frosted: Boolean,
    dark: Boolean,
    shape: Shape,
    blur: Dp,
    modifier: Modifier,
    clip: Boolean,
    tint: Color?,
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val zoom = LocalWallpaperZoom.current
    Box(
        modifier
            .onGloballyPositioned {
                origin = it.positionInRoot()
                rootSize = it.findRootCoordinates().size
            }
            .then(if (clip) Modifier.clip(shape) else Modifier),
    ) {
        var drawn = false
        if (frosted && wallpaper != null && rootSize != IntSize.Zero) {
            val sigma = with(density) { (blur * FROST_BLUR).toPx() } * 0.57735f + 0.5f
            val copy by produceState(GlassBlur.cached(wallpaper, sigma), wallpaper, sigma) {
                value = GlassBlur.cached(wallpaper, sigma) ?: withContext(Dispatchers.Default) { GlassBlur.of(wallpaper, sigma) }
            }
            val bitmap = copy
            if (bitmap != null) {
                drawn = true
                val image = remember(bitmap) { bitmap.asImageBitmap() }
                Canvas(Modifier.matchParentSize()) {
                    val crop = wallpaperCrop(IntSize(wallpaper.width, wallpaper.height), rootSize, wallpaperX(), zoom.scale.value)
                    // Copy pixels per screen pixel.
                    val k = image.width.toFloat() / crop.size.width
                    val w = (size.width * k).toInt().coerceIn(1, image.width)
                    val h = (size.height * k).toInt().coerceIn(1, image.height)
                    val x = ((origin.x - crop.offset.x) * k).toInt().coerceIn(0, image.width - w)
                    val y = ((origin.y - crop.offset.y) * k).toInt().coerceIn(0, image.height - h)
                    drawImage(
                        image, srcOffset = IntOffset(x, y), srcSize = IntSize(w, h),
                        dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Low,
                    )
                }
            }
        }
        val milk = if (dark) Color(0xFF1C1C1E).copy(alpha = if (drawn) 0.55f else 0.85f) else Color.White.copy(alpha = if (drawn) 0.45f else 0.8f)
        Box(Modifier.matchParentSize().background(milk))
        if (tint != null) Box(Modifier.matchParentSize().background(tint.copy(alpha = if (dark) 0.5f else 0.6f)))
    }
}

/** One UI blurs what's behind its panels more than iOS's glass does. */
private const val FROST_BLUR = 1.8f
