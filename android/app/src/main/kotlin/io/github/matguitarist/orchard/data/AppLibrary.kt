package io.github.matguitarist.orchard.data

/** How often and how lately the owner opened an app from Orchard: the App Library's Suggestions (S-015). */
data class LaunchStats(val count: Int, val last: Long)

/** Which of the phone's profiles an app lives in (S-042). */
enum class Profile { Personal, Work, Private }

/** A work profile or a private space, and whether it's paused or locked now (its apps unreadable). */
data class ProfileState(val kind: Profile, val serial: Long, val locked: Boolean)

/** What the App Library needs to know of an app, without Android's types, so it can be tested. */
data class LibraryApp(val key: AppKey, val category: Category, val installedAt: Long, val profile: Profile = Profile.Personal)

/** What one tile of the App Library gathers. */
sealed interface LibraryGroup {
    data object Suggestions : LibraryGroup
    data object RecentlyAdded : LibraryGroup
    data class Of(val category: Category) : LibraryGroup
    /** The work profile's apps, or the private space's (S-042). */
    data class OfProfile(val profile: Profile) : LibraryGroup
}

/** [locked]: a paused work profile or a locked private space, whose apps can't be shown. */
data class LibraryTile(val group: LibraryGroup, val apps: List<AppKey>, val locked: Boolean = false)

/**
 * The App Library's tiles (S-015): Suggestions (the apps opened last), Recently Added (installed in the last
 * 30 days, newest first), then one tile per category. Categories the owner uses most come first, and in each
 * tile the apps opened most; ties keep the order of [apps] (by label). The work profile and the private space
 * close the list with a tile each (S-042); their apps stay out of the categories, and the private space's out
 * of Suggestions and Recently Added too.
 */
object AppLibrary {
    const val SUGGESTIONS = 4
    const val RECENT_DAYS = 30L
    private const val DAY_MS = 86_400_000L

    fun tiles(
        all: List<LibraryApp>,
        launches: Map<AppKey, LaunchStats>,
        now: Long,
        profiles: List<ProfileState> = emptyList(),
        /** Hidden apps (S-043) are in no tile. */
        hidden: Set<AppKey> = emptySet(),
    ): List<LibraryTile> {
        val apps = if (hidden.isEmpty()) all else all.filter { it.key !in hidden }
        val shared = apps.filter { it.profile != Profile.Private }
        val installed = shared.mapTo(HashSet()) { it.key }
        val count = { key: AppKey -> launches[key]?.count ?: 0 }
        val suggestions = launches.entries
            .filter { it.key in installed }
            .sortedByDescending { it.value.last }
            .take(SUGGESTIONS)
            .map { it.key }
        val recent = shared
            .filter { it.installedAt > 0 && now - it.installedAt <= RECENT_DAYS * DAY_MS }
            .sortedByDescending { it.installedAt }
            .map { it.key }
        val categories = apps
            .filter { it.profile == Profile.Personal }
            .groupBy { it.category }
            .map { (category, members) -> category to members.map { it.key }.sortedByDescending(count) }
            .sortedWith(compareByDescending<Pair<Category, List<AppKey>>> { (_, keys) -> keys.sumOf(count) }.thenBy { it.first.ordinal })
            .map { (category, keys) -> LibraryTile(LibraryGroup.Of(category), keys) }
        val profileTiles = listOf(Profile.Work, Profile.Private).mapNotNull { kind ->
            val state = profiles.firstOrNull { it.kind == kind }
            val members = apps.filter { it.profile == kind }.map { it.key }.sortedByDescending(count)
            if (state == null && members.isEmpty()) return@mapNotNull null
            val locked = state?.locked == true
            LibraryTile(LibraryGroup.OfProfile(kind), if (locked) emptyList() else members, locked)
        }
        return buildList {
            if (suggestions.isNotEmpty()) add(LibraryTile(LibraryGroup.Suggestions, suggestions))
            if (recent.isNotEmpty()) add(LibraryTile(LibraryGroup.RecentlyAdded, recent))
            addAll(categories)
            addAll(profileTiles)
        }
    }
}
