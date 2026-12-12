package io.github.matguitarist.orchard.data

import io.github.matguitarist.androidlib.glass.GlassStrength

import android.content.Context

/** Small settings that aren't layout: which welcome cards were answered, where new apps go. */
class Prefs(context: Context) {
    private val prefs = context.getSharedPreferences("orchard", Context.MODE_PRIVATE)

    var homeAsked: Boolean
        get() = prefs.getBoolean("homeAsked", false)
        set(value) = prefs.edit().putBoolean("homeAsked", value).apply()

    var glassAsked: Boolean
        get() = prefs.getBoolean("glassAsked", false)
        set(value) = prefs.edit().putBoolean("glassAsked", value).apply()

    /** How icons are drawn (M4). */
    var iconStyle: IconStyle
        get() = IconStyle(
            shape = IconShape.fromId(prefs.getString("iconShape", null)),
            pack = prefs.getString("iconPack", null),
            packFallback = PackFallback.fromId(prefs.getString("packFallback", null)),
            look = IconLook.fromId(prefs.getString("iconLook", null)),
            appearance = IconAppearance.fromId(prefs.getString("iconAppearance", null)),
            tint = prefs.getInt("iconTint", IconStyle.DEFAULT_TINT),
            size = IconSize.fromId(prefs.getString("iconSize", null)),
        )
        set(value) = prefs.edit()
            .putString("iconShape", value.shape.id)
            .putString("iconPack", value.pack)
            .putString("packFallback", value.packFallback.id)
            .putString("iconLook", value.look.id)
            .putString("iconAppearance", value.appearance.id)
            .putInt("iconTint", value.tint)
            .putString("iconSize", value.size.id)
            .apply()

    /** The glass strength slider, 0 Clear to 1 Tinted (S-037). */
    var glassStrength: Float
        get() = prefs.getFloat("glassStrength", GlassStrength.DEFAULT)
        set(value) = prefs.edit().putFloat("glassStrength", value).apply()

    /** Search asked for the contacts once (S-049); Android's own answer stands after that. */
    var contactsAsked: Boolean
        get() = prefs.getBoolean("contactsAsked", false)
        set(value) = prefs.edit().putBoolean("contactsAsked", value).apply()

    /** The wallpaper slides with the pages (S-046); off by default, as on iOS. */
    var panWallpaper: Boolean
        get() = prefs.getBoolean("panWallpaper", false)
        set(value) = prefs.edit().putBoolean("panWallpaper", value).apply()

    /** Settings › Show App Names: the names under the pages' icons; on by default, as on iOS. */
    var showLabels: Boolean
        get() = prefs.getBoolean("showLabels", true)
        set(value) = prefs.edit().putBoolean("showLabels", value).apply()

    /** Weekly Back Up's folder, a document tree URI, or null when it's off (S-051). */
    var backupFolder: String?
        get() = prefs.getString("backupFolder", null)
        set(value) = prefs.edit().putString("backupFolder", value).apply()

    /** The day of Weekly Back Up's last copy, ISO (S-051). */
    var lastBackup: java.time.LocalDate?
        get() = prefs.getString("lastBackup", null)?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }
        set(value) = prefs.edit().putString("lastBackup", value?.toString()).apply()

    /** Where a newly installed app goes (S-019). */
    var newApps: NewApps
        get() = NewApps.entries.firstOrNull { it.id == prefs.getString("newApps", null) } ?: NewApps.HomeScreen
        set(value) = prefs.edit().putString("newApps", value.id).apply()
}

/** Where a newly installed app goes (S-019): a free cell on the pages, or only the App Library. */
enum class NewApps(val id: String) { HomeScreen("home"), AppLibraryOnly("library") }
