package io.github.matguitarist.orchard.data

import android.content.Context

/** Small flags that aren't layout: which welcome cards were already answered. */
class Prefs(context: Context) {
    private val prefs = context.getSharedPreferences("orchard", Context.MODE_PRIVATE)

    var homeAsked: Boolean
        get() = prefs.getBoolean("homeAsked", false)
        set(value) = prefs.edit().putBoolean("homeAsked", value).apply()

    var glassAsked: Boolean
        get() = prefs.getBoolean("glassAsked", false)
        set(value) = prefs.edit().putBoolean("glassAsked", value).apply()
}
