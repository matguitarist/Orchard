package io.github.matguitarist.orchard.data

/** The language choice in Settings (S-011): the phone's, or one of Orchard's two. */
enum class AppLanguage(val tag: String) {
    System(""),
    English("en"),
    French("fr");

    companion object {
        /** From the app's locale list as Android stores it ("" when it follows the phone). */
        fun fromTags(tags: String): AppLanguage {
            val first = tags.substringBefore(',').substringBefore('-').substringBefore('_').lowercase()
            return entries.firstOrNull { it != System && it.tag == first } ?: System
        }
    }
}
