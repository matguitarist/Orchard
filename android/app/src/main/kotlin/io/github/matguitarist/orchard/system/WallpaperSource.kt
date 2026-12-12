package io.github.matguitarist.orchard.system

import io.github.matguitarist.androidlib.glass.GlassBlur

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/**
 * Orchard's own copy of the wallpaper, which the glass blurs and bends.
 * From Android 14, WallpaperManager.getDrawable throws unless the app has All files access.
 */
object WallpaperSource {
    private const val TAG = "Orchard.Wallpaper"

    fun hasAccess(): Boolean = Environment.isExternalStorageManager()

    fun accessIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + context.packageName))

    /** The home wallpaper scaled to the screen's height, or null (no access, or a live wallpaper). */
    fun read(context: Context): ImageBitmap? {
        if (!hasAccess()) return null
        return try {
            val manager = WallpaperManager.getInstance(context)
            val drawable = manager.getDrawable(WallpaperManager.FLAG_SYSTEM) ?: return null
            val screenH = context.resources.displayMetrics.heightPixels
            val w = drawable.intrinsicWidth.coerceAtLeast(1)
            val h = drawable.intrinsicHeight.coerceAtLeast(1)
            val scale = screenH.toFloat() / h
            val bitmap = drawable.toBitmap((w * scale).toInt().coerceAtLeast(1), screenH)
            Log.i(TAG, "wallpaper read: ${bitmap.width}x${bitmap.height}")
            // A hardware bitmap, which stays on the GPU: a CPU bitmap was uploaded again (10 MB, up to 50 ms) as the
            // panning wallpaper was drawn, on every frame while mutable and after every pause once immutable.
            val image = (bitmap.copy(Bitmap.Config.HARDWARE, false) ?: bitmap.copy(Bitmap.Config.ARGB_8888, false)).asImageBitmap()
            // The glass blurs a CPU copy, made here rather than on the main thread.
            GlassBlur.prepare(image, bitmap)
            image
        } catch (e: SecurityException) {
            Log.w(TAG, "wallpaper refused", e)
            null
        }
    }
}
