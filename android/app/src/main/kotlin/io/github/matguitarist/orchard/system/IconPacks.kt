package io.github.matguitarist.orchard.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import io.github.matguitarist.orchard.data.AppFilter
import org.xmlpull.v1.XmlPullParser

/** An installed icon pack (S-030), as the Customize sheet lists it. */
class IconPack(val packageName: String, val label: String, val icon: ImageBitmap?)

/** A pack ready to draw from: its resources and its appfilter. */
class LoadedPack(val packageName: String, private val res: Resources, val filter: AppFilter) {
    fun drawable(name: String): Drawable? {
        val id = res.getIdentifier(name, "drawable", packageName).takeIf { it != 0 } ?: res.getIdentifier(name, "mipmap", packageName)
        if (id == 0) return null
        return runCatching { res.getDrawable(id, null) }.getOrNull()
    }
}

/** Finds icon packs the way other launchers do, and reads their appfilter from res/xml, res/raw or assets. */
class IconPacks(private val context: Context) {
    private val pm = context.packageManager
    private val loaded = HashMap<String, LoadedPack?>()

    fun installed(): List<IconPack> {
        val size = (context.resources.displayMetrics.density * 40).toInt()
        return THEME_ACTIONS
            .flatMap { pm.queryIntentActivities(Intent(it), PackageManager.GET_META_DATA) }
            .distinctBy { it.activityInfo.packageName }
            .map { info ->
                val app = info.activityInfo.applicationInfo
                IconPack(info.activityInfo.packageName, app.loadLabel(pm).toString(), runCatching { app.loadIcon(pm).toBitmap(size, size).asImageBitmap() }.getOrNull())
            }
            .sortedBy { it.label.lowercase() }
    }

    @Synchronized
    fun load(packageName: String): LoadedPack? = loaded.getOrPut(packageName) {
        runCatching {
            val res = pm.getResourcesForApplication(packageName)
            LoadedPack(packageName, res, readFilter(res, packageName) ?: return@runCatching null)
        }.getOrNull()
    }

    /** Forget what was read: a pack was updated, or another one chosen. */
    @Synchronized
    fun clear() = loaded.clear()

    private fun readFilter(res: Resources, pkg: String): AppFilter? {
        res.getIdentifier("appfilter", "xml", pkg).takeIf { it != 0 }?.let { id ->
            val parser = res.getXml(id)
            return AppFilter.from(sequence {
                while (parser.next() != XmlPullParser.END_DOCUMENT) {
                    if (parser.eventType != XmlPullParser.START_TAG) continue
                    yield(parser.name to (0 until parser.attributeCount).associate { parser.getAttributeName(it) to parser.getAttributeValue(it) })
                }
            }.toList().asSequence()).also { parser.close() }
        }
        res.getIdentifier("appfilter", "raw", pkg).takeIf { it != 0 }?.let { id ->
            return AppFilter.parse(res.openRawResource(id).bufferedReader().use { it.readText() })
        }
        return runCatching { AppFilter.parse(res.assets.open("appfilter.xml").bufferedReader().use { it.readText() }) }.getOrNull()
    }

    companion object {
        /** How packs announce themselves: ADW's and Nova's. */
        val THEME_ACTIONS = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME")
    }
}
