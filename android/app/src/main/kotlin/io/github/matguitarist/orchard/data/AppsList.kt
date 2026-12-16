package io.github.matguitarist.orchard.data

import java.text.Collator
import java.util.Locale

/** One UI's Apps screen (S-063): its tabs, and each tab's apps from A to Z, in pages. */
object AppsList {
    /** A tab of the Apps screen: personal always; the work profile and private space when the phone has them. */
    data class Tab(val profile: Profile, val locked: Boolean)

    fun tabs(profiles: List<ProfileState>): List<Tab> =
        listOf(Tab(Profile.Personal, locked = false)) +
            listOf(Profile.Work, Profile.Private).mapNotNull { kind -> profiles.firstOrNull { it.kind == kind }?.let { Tab(kind, it.locked) } }

    /** A to Z in [locale]'s alphabet: accents sort with their letter (é with e), and case doesn't count. */
    fun <T> sorted(items: List<T>, locale: Locale = Locale.getDefault(), label: (T) -> String): List<T> {
        val collator = Collator.getInstance(locale).apply { strength = Collator.SECONDARY }
        return items.sortedWith { a, b -> collator.compare(label(a), label(b)) }
    }

    /** The apps of one tab, not hidden (S-020's hidden apps stay hidden here too). */
    fun <T> of(items: List<T>, tab: Tab, hidden: Set<AppKey>, key: (T) -> AppKey, profile: (T) -> Profile): List<T> =
        items.filter { profile(it) == tab.profile && key(it) !in hidden }

    /** Pages of [perPage] apps; an empty tab still has one, empty, page. */
    fun <T> pages(items: List<T>, perPage: Int): List<List<T>> = items.chunked(perPage.coerceAtLeast(1)).ifEmpty { listOf(emptyList()) }
}
