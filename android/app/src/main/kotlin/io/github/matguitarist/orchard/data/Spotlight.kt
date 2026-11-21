package io.github.matguitarist.orchard.data

/** A contact Search can show (S-049): what opens it in Contacts, and its name. */
data class ContactHit(val id: Long, val lookupKey: String, val name: String)

/** A page of Android's Settings Search can open (S-049): the intent action, and its name. */
data class SettingsPage(val action: String, val label: String)

/**
 * Search from any page (S-049): apps first, then contacts, then the phone's settings, each matched the way the
 * App Library matches apps (a word's start, accents ignored).
 */
object Spotlight {
    const val MAX_APPS = 8
    const val MAX_CONTACTS = 5
    const val MAX_SETTINGS = 4
    const val SUGGESTIONS = 4

    data class Results<A>(val apps: List<A>, val contacts: List<ContactHit>, val settings: List<SettingsPage>) {
        val isEmpty get() = apps.isEmpty() && contacts.isEmpty() && settings.isEmpty()
    }

    /** What [query] finds; nothing for a blank query. Within a group, names that start with it come first. */
    fun <A> search(query: String, apps: List<A>, label: (A) -> String, contacts: List<ContactHit>, settings: List<SettingsPage>): Results<A> {
        if (query.isBlank()) return Results(emptyList(), emptyList(), emptyList())
        val q = AppSearch.normalize(query)
        fun <T> find(items: List<T>, name: (T) -> String, max: Int) = items
            .filter { AppSearch.matches(name(it), query) }
            .sortedWith(compareBy({ !AppSearch.normalize(name(it)).startsWith(q) }, { AppSearch.normalize(name(it)) }))
            .take(max)
        return Results(find(apps, label, MAX_APPS), find(contacts, ContactHit::name, MAX_CONTACTS), find(settings, SettingsPage::label, MAX_SETTINGS))
    }

    const val MAX_SHORTCUTS = 4

    /** What of [items] [query] finds by [name], those whose name starts with it first; nothing for a blank query. */
    fun <T> matching(query: String, items: List<T>, name: (T) -> String, max: Int): List<T> {
        if (query.isBlank()) return emptyList()
        val q = AppSearch.normalize(query)
        return items.filter { AppSearch.matches(name(it), query) }
            .sortedWith(compareBy({ !AppSearch.normalize(name(it)).startsWith(q) }, { AppSearch.normalize(name(it)) }))
            .take(max)
    }

    /** Before a query: the apps opened last, most recent first. */
    fun <A> suggestions(apps: List<A>, key: (A) -> AppKey, launches: Map<AppKey, LaunchStats>): List<A> =
        apps.filter { launches[key(it)] != null }.sortedByDescending { launches.getValue(key(it)).last }.take(SUGGESTIONS)}
