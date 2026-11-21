package io.github.matguitarist.orchard.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.roundToInt

/**
 * Clips to [shape] like Modifier.clip, for the continuous-corner shapes. Those are paths, and the GPU renderer
 * clips to a path by drawing a mask on the CPU and uploading it on every frame the clipped content is drawn:
 * the dock and a widget's frame did that on every frame of a page swipe. Here the mask is drawn once per size
 * and kept as a texture; the content is drawn into its own layer and cut by the mask.
 */
fun Modifier.maskClip(shape: Shape): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
        val w = size.width.roundToInt()
        val h = size.height.roundToInt()
        if (w <= 0 || h <= 0) return@drawWithCache onDrawWithContent {}
        val mask = ImageBitmap(w, h, ImageBitmapConfig.Alpha8)
        val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
        Canvas(mask).drawPath(path, Paint().apply { isAntiAlias = true })
        onDrawWithContent {
            drawContent()
            drawImage(mask, blendMode = BlendMode.DstIn)
        }
    }
