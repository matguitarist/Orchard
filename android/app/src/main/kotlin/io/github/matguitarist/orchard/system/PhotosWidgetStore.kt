package io.github.matguitarist.orchard.system

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Stores the user's chosen photo for the built-in Photos widget inside app-private storage so it stays
 * readable after reboots without needing storage permissions or persistent URI grants.
 */
object PhotosWidgetStore {
    private const val TAG = "Orchard.PhotosWidget"
    private const val FILE_NAME = "widget_photo.jpg"
    private const val MAX_EDGE = 1080

    private fun file(context: Context) = File(context.filesDir, FILE_NAME)

    fun load(context: Context): ImageBitmap? {
        val f = file(context)
        if (!f.exists()) return null
        return runCatching {
            BitmapFactory.decodeFile(f.absolutePath)?.onGpu(owned = true)
        }.onFailure { Log.w(TAG, "load failed", it) }.getOrNull()
    }

    fun save(context: Context, uri: Uri): ImageBitmap? = runCatching {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val w = info.size.width.coerceAtLeast(1)
            val h = info.size.height.coerceAtLeast(1)
            val longest = max(w, h)
            if (longest > MAX_EDGE) {
                val scale = MAX_EDGE.toFloat() / longest
                decoder.setTargetSize((w * scale).roundToInt().coerceAtLeast(1), (h * scale).roundToInt().coerceAtLeast(1))
            }
        }
        val target = file(context)
        val tmp = File(context.filesDir, "$FILE_NAME.tmp")
        FileOutputStream(tmp).use { out -> bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out) }
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        bitmap.onGpu(owned = true)
    }.onFailure { Log.w(TAG, "save failed", it) }.getOrNull()
}
