package io.github.matguitarist.orchard.system

import io.github.matguitarist.androidlib.glass.GlassBlur

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Orchard's own copy of the wallpaper, which the glass blurs and bends, plus applying a chosen photo as
 * wallpaper from Customize. From Android 14, WallpaperManager.getDrawable throws unless the app has All files access.
 */
object WallpaperSource {
    private const val TAG = "Orchard.Wallpaper"

    enum class WallpaperTarget(val flags: Int) {
        Home(WallpaperManager.FLAG_SYSTEM),
        Lock(WallpaperManager.FLAG_LOCK),
        Both(WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK),
    }

    fun hasAccess(): Boolean = Environment.isExternalStorageManager()

    fun accessIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + context.packageName))

    /** Android's own Wallpaper & Style picker (for live wallpapers and Pixel styles). */
    fun systemPickerIntent(): Intent = Intent(Intent.ACTION_SET_WALLPAPER)

    /** Decodes a photo from [uri] scaled to fit within [maxEdge] pixels, respecting EXIF orientation. */
    private fun decodeScaled(context: Context, uri: Uri, maxEdge: Int): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val w = info.size.width.coerceAtLeast(1)
            val h = info.size.height.coerceAtLeast(1)
            val longest = max(w, h)
            if (longest > maxEdge) {
                val scale = maxEdge.toFloat() / longest
                decoder.setTargetSize((w * scale).roundToInt().coerceAtLeast(1), (h * scale).roundToInt().coerceAtLeast(1))
            }
        }
    }

    /** A small preview of a chosen wallpaper photo for the Customize sheet. */
    fun decodePreview(context: Context, uri: Uri, maxEdge: Int = 512): ImageBitmap? = runCatching {
        decodeScaled(context, uri, maxEdge).onGpu(owned = true)
    }.onFailure { Log.w(TAG, "preview failed", it) }.getOrNull()

    /** Applies [uri] as the phone's wallpaper for [target]. Call off the main thread. */
    fun apply(context: Context, uri: Uri, target: WallpaperTarget): Boolean = runCatching {
        val maxEdge = (context.resources.displayMetrics.heightPixels * 2).coerceAtLeast(2400)
        val bitmap = decodeScaled(context, uri, maxEdge)
        try {
            WallpaperManager.getInstance(context).setBitmap(bitmap, null, true, target.flags)
            true
        } finally {
            bitmap.recycle()
        }
    }.onFailure { Log.w(TAG, "apply failed", it) }.getOrDefault(false)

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
