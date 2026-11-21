package io.github.matguitarist.orchard.data

import android.content.pm.ApplicationInfo

/**
 * The App Library's categories, as on iOS 27 (S-015), and the name a new folder takes (S-012).
 * [id] is what layout.db and shared/categories.json store.
 */
enum class Category(val id: String) {
    Utilities("utilities"),
    Productivity("productivity"),
    Social("social"),
    Creativity("creativity"),
    Entertainment("entertainment"),
    Reading("reading"),
    Shopping("shopping"),
    Health("health"),
    Travel("travel"),
    Games("games"),
    Other("other");

    companion object {
        fun fromId(id: String?): Category? = entries.firstOrNull { it.id == id }

        /** What an app says of itself in its manifest (android:appCategory), when it says anything. */
        fun fromAndroid(category: Int): Category? = when (category) {
            ApplicationInfo.CATEGORY_GAME -> Games
            ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> Entertainment
            ApplicationInfo.CATEGORY_IMAGE -> Creativity
            ApplicationInfo.CATEGORY_SOCIAL -> Social
            ApplicationInfo.CATEGORY_NEWS -> Reading
            ApplicationInfo.CATEGORY_MAPS -> Travel
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> Productivity
            ApplicationInfo.CATEGORY_ACCESSIBILITY -> Utilities
            else -> null
        }
    }
}

/**
 * Picks an app's category: the owner's choice (S-017) first, then the package map (shared/categories.json),
 * since most apps don't declare one or declare a vague one, then the app's own ApplicationInfo.category,
 * then Other. Choices are kept by package, so they hold for every activity and profile of an app, and
 * through its updates.
 */
class CategoryMap(private val byPackage: Map<String, Category>) {
    fun of(packageName: String, androidCategory: Int, chosen: Map<String, Category> = emptyMap()): Category =
        chosen[packageName] ?: byPackage[packageName] ?: Category.fromAndroid(androidCategory) ?: Category.Other

    companion object {
        val Empty = CategoryMap(emptyMap())

        /** Reads {"package": "category id", …}. Unknown ids are skipped. A flat object, so no JSON library. */
        fun parse(json: String): CategoryMap = CategoryMap(
            Regex(""""([^"]+)"\s*:\s*"([^"]+)"""").findAll(json)
                .mapNotNull { m -> Category.fromId(m.groupValues[2])?.let { m.groupValues[1] to it } }
                .toMap(),
        )
    }
}
