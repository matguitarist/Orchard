package io.github.matguitarist.orchard.data

import android.content.Context

/**
 * The categories the owner picked in the App Library (S-017), by package name: "package" -> category id.
 * A package name stays the same through updates, and SharedPreferences survive a reboot.
 */
class CategoryChoices(context: Context) {
    private val prefs = context.getSharedPreferences("categories", Context.MODE_PRIVATE)

    fun read(): Map<String, Category> = decode(prefs.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap())

    fun choose(packageName: String, category: Category) {
        prefs.edit().putString(packageName, category.id).apply()
    }

    /** Replaces every saved category choice (used when restoring a layout backup). */
    fun replaceAll(choices: Map<String, Category>) {
        prefs.edit().apply {
            clear()
            choices.forEach { (pkg, cat) -> putString(pkg, cat.id) }
        }.apply()
    }

    companion object {
        /** Unknown ids (from a later version, say) are skipped. */
        fun decode(stored: Map<String, String>): Map<String, Category> =
            stored.mapNotNull { (pkg, id) -> Category.fromId(id)?.let { pkg to it } }.toMap()
    }
}
