package io.github.matguitarist.orchard.system

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The files Export Layout and Import Layout use (S-044), through the picker's content URIs. */
class LayoutFiles(private val context: Context) {
    suspend fun write(uri: Uri, text: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }.isSuccess
    }

    /** The file's text, or null when it can't be read. */
    suspend fun read(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching { context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() } }.getOrNull()
    }
}
