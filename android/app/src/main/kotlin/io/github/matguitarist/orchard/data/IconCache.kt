package io.github.matguitarist.orchard.data

/**
 * What an icon is drawn from and how (S-035): [source] names it ("app:pkg/cls#serial", "shortcut:..."),
 * [packageName] is the app it belongs to, [version] changes when the source does, [style] is every setting
 * that changes the drawing. Two equal keys draw the same icon.
 */
data class IconKey(val source: String, val packageName: String, val version: Long, val style: String) {
    companion object {
        /** Every setting the renderer reads, and the owner's choice for this app, as one string. */
        fun styleOf(style: IconStyle, dark: Boolean, choice: IconChoice? = null, packed: Boolean = true): String = listOf(
            style.shape.id, if (packed) style.pack.orEmpty() else "", style.packFallback.id, style.look.id, dark,
            style.tint, style.renderDp, choice?.let(IconChoices::encode).orEmpty(),
        ).joinToString("|")
    }
}

/**
 * The drawn icons (S-035), the least recently used dropped past [capacity]. Switching a look back and forth, or
 * reloading apps, draws nothing twice; an app's update drops only its icons.
 */
class IconCache<V : Any>(private val capacity: Int) {
    private val map = LinkedHashMap<IconKey, V>(capacity, 0.75f, true)

    fun getOrPut(key: IconKey, draw: () -> V): V {
        synchronized(this) { map[key]?.let { return it } }
        val value = draw()
        synchronized(this) {
            map[key]?.let { return it }
            map[key] = value
            while (map.size > capacity) map.remove(map.keys.first())
            return value
        }
    }

    /** Drops every icon of [packageName]: it was updated, removed or changed. */
    @Synchronized
    fun invalidate(packageName: String) {
        map.keys.removeAll { it.packageName == packageName }
    }

    @Synchronized
    fun clear() = map.clear()

    val size: Int @Synchronized get() = map.size
}
