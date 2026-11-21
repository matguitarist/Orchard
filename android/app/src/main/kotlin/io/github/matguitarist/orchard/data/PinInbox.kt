package io.github.matguitarist.orchard.data

import android.content.Context

/**
 * Shortcuts an app asked to pin and the owner accepted (S-018), until the Home Screen places them. Kept on
 * disk, so one accepted while Orchard's process was gone still lands; [listener] hears of new ones at once.
 */
object PinInbox {
    var listener: (() -> Unit)? = null

    fun add(context: Context, key: ShortcutKey) {
        prefs(context).edit().putString(encode(key), "").apply()
        listener?.invoke()
    }

    /** Takes every waiting shortcut, oldest order not kept (they land together). */
    fun drain(context: Context): List<ShortcutKey> {
        val p = prefs(context)
        val keys = p.all.keys.mapNotNull(::decode)
        if (keys.isNotEmpty()) p.edit().clear().apply()
        return keys
    }

    private fun prefs(context: Context) = context.getSharedPreferences("pins", Context.MODE_PRIVATE)

    /** "serial|package|id": the id comes last, as it may hold any character. */
    fun encode(key: ShortcutKey) = "${key.userSerial}|${key.packageName}|${key.id}"

    fun decode(s: String): ShortcutKey? {
        val parts = s.split('|', limit = 3)
        if (parts.size != 3) return null
        return ShortcutKey(parts[1], parts[2], parts[0].toLongOrNull() ?: return null)
    }
}
