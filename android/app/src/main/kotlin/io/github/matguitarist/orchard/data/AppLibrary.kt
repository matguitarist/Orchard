package io.github.matguitarist.orchard.data

/** How often and how lately the owner opened an app from Orchard: the App Library's Suggestions (S-015). */
data class LaunchStats(val count: Int, val last: Long)

/** What the App Library needs to know of an app, without Android's types, so it can be tested. */
data class LibraryApp(val key: AppKey, val category: Category, val installedAt: Long)

/** What one tile of the App Library gathers. */
sealed interface LibraryGroup {
    data object Suggestions : LibraryGroup
    data object RecentlyAdded : LibraryGroup
    data class Of(val category: Category) : LibraryGroup
}

data class LibraryTile(val group: LibraryGroup, val apps: List<AppKey>)

/**
 * The App Library's tiles (S-015): Suggestions (the apps opened last), Recently Added (installed in the last
 * 30 days, newest first), then one tile per category. Categories the owner uses most come first, and in each
 * tile the apps opened most; ties keep the order of [apps] (by label).
 */
object AppLibrary {
    const val SUGGESTIONS = 4
    const val RECENT_DAYS = 30L
    private const val DAY_MS = 86_400_000L

    fun tiles(apps: List<LibraryApp>, launches: Map<AppKey, LaunchStats>, now: Long): List<LibraryTile> {
        val installed = apps.mapTo(HashSet()) { it.key }
        val count = { key: AppKey -> launches[key]?.count ?: 0 }
        val suggestions = launches.entries
            .filter { it.key in installed }
            .sortedByDescending { it.value.last }
            .take(SUGGESTIONS)
            .map { it.key }
        val recent = apps
            .filter { it.installedAt > 0 && now - it.installedAt <= RECENT_DAYS * DAY_MS }
            .sortedByDescending { it.installedAt }
            .map { it.key }
        val categories = apps
            .groupBy { it.category }
            .map { (category, members) -> category to members.map { it.key }.sortedByDescending(count) }
            .sortedWith(compareByDescending<Pair<Category, List<AppKey>>> { (_, keys) -> keys.sumOf(count) }.thenBy { it.first.ordinal })
            .map { (category, keys) -> LibraryTile(LibraryGroup.Of(category), keys) }
        return buildList {
            if (suggestions.isNotEmpty()) add(LibraryTile(LibraryGroup.Suggestions, suggestions))
            if (recent.isNotEmpty()) add(LibraryTile(LibraryGroup.RecentlyAdded, recent))
            addAll(categories)
        }
    }
}
