package io.github.matguitarist.orchard.system

import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.matguitarist.orchard.data.IconCache
import io.github.matguitarist.orchard.data.IconChoice
import io.github.matguitarist.orchard.data.IconKey
import io.github.matguitarist.orchard.data.IconSource
import io.github.matguitarist.orchard.data.IconStyle

/**
 * Every icon Orchard shows (S-035): apps, Edit Icon's own icon and shortcuts, drawn the one way, source → pack or
 * choice → shape → look → work badge, and kept in one cache. A setting change gives new keys, so every surface
 * that reads again gets the new drawing; a package change drops that app's icons.
 */
class IconRepository(private val context: Context) {
    private val renderer = IconRenderer(context)
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    /** The installed icon packs (S-030). */
    val packs = IconPacks(context)
    private val cache = IconCache<ImageBitmap>(CAPACITY)
    private val density get() = context.resources.displayMetrics.densityDpi
    private fun px(style: IconStyle) = (context.resources.displayMetrics.density * style.renderDp).toInt()

    /** [info]'s icon as Customize and Edit Icon say, [choices] being the owner's per-app picks. */
    fun app(info: LauncherActivityInfo, serial: Long, style: IconStyle, dark: Boolean, choices: Map<String, IconChoice>): ImageBitmap {
        val component = info.componentName.let { "${it.packageName}/${it.className}" }
        val choice = (IconSource.of(component, style, choices) as? IconSource.Chosen)?.choice
        val key = IconKey("app:$component#$serial", info.componentName.packageName, 0, IconKey.styleOf(style, dark, choice))
        return cache.getOrPut(key) {
            val chosen = choice?.let { packs.load(it.pack)?.drawable(it.drawable) }
            val pack = style.pack?.let(packs::load)
            renderer.render(info.getIcon(density), info.user, style, px(style), component, pack, chosen, dark).finished()
        }
    }

    /** [info]'s own icon in the shape and look, without the pack or a choice: Edit Icon's first row (S-031). */
    fun own(info: LauncherActivityInfo, serial: Long, style: IconStyle, dark: Boolean): ImageBitmap {
        val component = info.componentName.flattenToString()
        val key = IconKey("own:$component#$serial", info.componentName.packageName, 0, IconKey.styleOf(style, dark, packed = false))
        return cache.getOrPut(key) { renderer.render(info.getIcon(density), info.user, style.copy(pack = null), px(style), systemDark = dark).finished() }
    }

    /** A shortcut's icon in the same shape and look as the apps (S-035), or null when the app gives none. */
    fun shortcut(info: ShortcutInfo, serial: Long, style: IconStyle, dark: Boolean): ImageBitmap? {
        val key = IconKey("shortcut:${info.`package`}/${info.id}#$serial", info.`package`, info.lastChangedTimestamp, IconKey.styleOf(style, dark, packed = false))
        return runCatching {
            cache.getOrPut(key) {
                val drawable = launcherApps.getShortcutIconDrawable(info, density) ?: error("no icon")
                renderer.render(drawable, info.userHandle, style.copy(pack = null), px(style), systemDark = dark).finished()
            }
        }.getOrNull()
    }

    /** [packageName] was installed, updated or removed: its icons are drawn again; a pack's, every icon. */
    fun invalidate(packageName: String) {
        if (packs.isLoaded(packageName)) {
            packs.clear()
            cache.clear()
        } else {
            cache.invalidate(packageName)
        }
    }

    /**
     * A drawn icon, done changing: a hardware bitmap, uploaded here, off the main thread, and kept by the GPU, so
     * no frame uploads it. Nothing reads an icon's pixels after this.
     */
    private fun Bitmap.finished(): ImageBitmap {
        val hardware = copy(Bitmap.Config.HARDWARE, false) ?: return asImageBitmap()
        recycle()
        return hardware.asImageBitmap()
    }

    private companion object {
        /** About three looks of a full phone's apps and shortcuts, a few MB each look. */
        const val CAPACITY = 400
    }
}
