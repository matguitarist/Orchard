package io.github.matguitarist.orchard.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import io.github.matguitarist.orchard.data.AppFilter
import java.util.concurrent.ConcurrentHashMap
import org.xmlpull.v1.XmlPullParser
import android.content.res.XmlResourceParser

private inline fun <T> XmlResourceParser.use(block: (XmlResourceParser) -> T): T = try { block(this) } finally { close() }

/** An installed icon pack (S-030), as the Customize sheet lists it. */
class IconPack(val packageName: String, val label: String, val icon: ImageBitmap?)

/** A pack ready to draw from: its resources and its appfilter. */
class LoadedPack(val packageName: String, val res: Resources, val filter: AppFilter) {
    private val ids = ConcurrentHashMap<String, Int>()

    fun drawable(name: String): Drawable? {
        val id = ids.computeIfAbsent(name) {
            res.getIdentifier(it, "drawable", packageName).takeIf { id -> id != 0 }
                ?: res.getIdentifier(it, "mipmap", packageName)
        }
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
                IconPack(info.activityInfo.packageName, app.loadLabel(pm).toString(), runCatching { app.loadIcon(pm).onGpu(size, size) }.getOrNull())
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

    /**
     * Every icon [packageName] offers, for Edit Icon (S-031): its drawable.xml when it has one, else the icons of
     * its appfilter. [suggested] (the pack's own icon for the app) comes first.
     */
    fun drawableNames(packageName: String, suggested: String?): List<String> {
        val pack = load(packageName) ?: return emptyList()
        val listed = runCatching {
            val id = pack.res.getIdentifier("drawable", "xml", packageName)
            if (id == 0) null else pack.res.getXml(id).use { parser ->
                buildList<String> {
                    while (parser.next() != XmlPullParser.END_DOCUMENT) {
                        if (parser.eventType == XmlPullParser.START_TAG && parser.name == "item") parser.getAttributeValue(null, "drawable")?.let(::add)
                    }
                }
            }
        }.getOrNull().orEmpty()
        val names = (listed.ifEmpty { pack.filter.items.values.toList() }).filter { it.isNotBlank() }.distinct()
        return listOfNotNull(suggested?.takeIf { pack.drawable(it) != null }) + (names - setOfNotNull(suggested)).sorted()
    }

    /** What [packageName] would draw for [component], to suggest it first. */
    fun suggestion(packageName: String, component: String): String? = load(packageName)?.filter?.drawableFor(component)

    /** One of a pack's icons, small, for the picker's grid. */
    fun preview(packageName: String, name: String, px: Int): ImageBitmap? =
        load(packageName)?.drawable(name)?.let { runCatching { it.onGpu(px, px) }.getOrNull() }

    @Synchronized
    fun isLoaded(packageName: String) = packageName in loaded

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
