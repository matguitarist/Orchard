package io.github.matguitarist.orchard.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The wallpaper zoom of S-040: Orchard's wallpaper copy grows to [LAUNCHED] as an app opens, in step with the
 * system's 155 ms open, and settles back when Orchard shows again. The glass reads the same zoom, so it keeps
 * matching the wallpaper behind it. Read only while drawing.
 */
@Stable
class WallpaperZoom {
    val scale = Animatable(1f)

    /** An app is opening. */
    suspend fun launch() = scale.animateTo(LAUNCHED, tween(LAUNCH_MS, easing = FastOutSlowInEasing))

    /** Orchard went behind an app or the lock screen: it comes back zoomed in. */
    suspend fun away() = scale.snapTo(LAUNCHED)

    /** Orchard shows again. */
    suspend fun settle() {
        if (scale.value != 1f) scale.animateTo(1f, spring(dampingRatio = 1f, stiffness = 200f))
    }

    companion object {
        const val LAUNCHED = 1.08f
        /** The system's app open on the Pixel (S-004). */
        const val LAUNCH_MS = 155
    }
}

/** The zoom the wallpaper copy and the glass draw with; 1 when nothing drives it. */
val LocalWallpaperZoom = staticCompositionLocalOf { WallpaperZoom() }
