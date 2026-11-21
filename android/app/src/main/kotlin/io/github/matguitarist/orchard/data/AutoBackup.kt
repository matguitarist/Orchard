package io.github.matguitarist.orchard.data

import java.time.LocalDate

/**
 * Weekly Back Up (S-051): when a copy of the layout is due, and which old copies go. Copies are named like
 * Export Layout's files, in either language, so only files ending in " <date>.json" with "Orchard" in their
 * name count; anything else in the folder is left alone.
 */
object AutoBackup {
    const val EVERY_DAYS = 7L
    const val KEEP = 4

    private val copy = Regex(""".*Orchard.* (\d{4}-\d{2}-\d{2})\.json""")

    fun due(last: LocalDate?, today: LocalDate): Boolean = last == null || !today.isBefore(last.plusDays(EVERY_DAYS))

    /** The date of a copy Orchard made, or null for any other file. */
    fun dateOf(name: String): LocalDate? = copy.matchEntire(name)?.groupValues?.get(1)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    /** The copies past the newest [keep], oldest last. */
    fun toDelete(names: Collection<String>, keep: Int = KEEP): List<String> =
        names.mapNotNull { n -> dateOf(n)?.let { n to it } }.sortedByDescending { it.second }.drop(keep).map { it.first }
}
