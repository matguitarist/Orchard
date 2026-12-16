package io.github.matguitarist.orchard.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import io.github.matguitarist.androidlib.glass.GlassPlatter

/**
 * The background of a [surface], in the material the theme gives it (S-059). Every dock, menu, panel and widget
 * background goes through here rather than drawing glass itself.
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
) {
    when (LocalOrchardTheme.current.material(surface)) {
        Material.LiquidGlass -> GlassPlatter(wallpaper, wallpaperX, frosted, dark, shape, blur, modifier, clip)
        // Nothing drawn, but the space is kept, so what sits on it stays where it was.
        Material.None -> androidx.compose.foundation.layout.Box(modifier)
    }
}
