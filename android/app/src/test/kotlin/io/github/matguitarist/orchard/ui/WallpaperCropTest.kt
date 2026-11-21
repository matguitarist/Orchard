package io.github.matguitarist.orchard.ui

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperCropTest {
    private val screen = IntSize(1000, 2000)
    private val image = IntSize(1000, 2000)

    @Test fun unzoomedCoversTheScreen() {
        val crop = wallpaperCrop(image, screen)
        assertEquals(IntOffset(0, 0), crop.offset)
        assertEquals(screen, crop.size)
    }

    @Test fun zoomGrowsAboutTheCenter() {
        val crop = wallpaperCrop(image, screen, zoom = WallpaperZoom.LAUNCHED)
        assertEquals(IntSize(1080, 2160), crop.size)
        assertEquals(IntOffset(-40, -80), crop.offset)
    }
}
