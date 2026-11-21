package io.github.matguitarist.orchard.data

import android.content.Context

/** Counts the apps opened from Orchard, on this phone only, for the App Library's Suggestions (S-015). */
class LaunchLog(context: Context) {
    private val prefs = context.getSharedPreferences("launches", Context.MODE_PRIVATE)

    fun read(): Map<AppKey, LaunchStats> = prefs.all.mapNotNull { (name, value) ->
        val key = keyOf(name) ?: return@mapNotNull null
        val (count, last) = (value as? String)?.split(',')?.takeIf { it.size == 2 } ?: return@mapNotNull null
        key to LaunchStats(count.toIntOrNull() ?: return@mapNotNull null, last.toLongOrNull() ?: return@mapNotNull null)
    }.toMap()

    /** One more launch of [key] at [now]: what it counts now. */
    fun record(key: AppKey, before: LaunchStats?, now: Long): LaunchStats {
        val stats = LaunchStats((before?.count ?: 0) + 1, now)
        prefs.edit().putString(nameOf(key), "${stats.count},${stats.last}").apply()
        return stats
    }

    /** Apps gone from the phone stop counting. */
    fun forget(keys: Collection<AppKey>) {
        if (keys.isEmpty()) return
        prefs.edit().apply { keys.forEach { remove(nameOf(it)) } }.apply()
    }

    private fun nameOf(key: AppKey) = "${key.userSerial}|${key.component}"

    private fun keyOf(name: String): AppKey? {
        val serial = name.substringBefore('|', "").toLongOrNull() ?: return null
        return AppKey(name.substringAfter('|'), serial)
    }
}
