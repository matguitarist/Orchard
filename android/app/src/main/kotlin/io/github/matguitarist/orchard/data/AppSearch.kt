package io.github.matguitarist.orchard.data

import java.text.Normalizer

/**
 * App Library search (S-016): a query matches a label when, ignoring case and accents, it starts the label,
 * starts one of its words, or starts its initials ("gm" finds "Google Maps").
 */
object AppSearch {
    private val marks = Regex("\\p{Mn}+")
    private val separators = Regex("[\\s\\p{Punct}]+")

    fun normalize(text: String): String =
        marks.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "").lowercase().trim()

    fun matches(label: String, query: String): Boolean {
        val q = normalize(query)
        if (q.isEmpty()) return true
        val l = normalize(label)
        if (l.startsWith(q)) return true
        val words = l.split(separators).filter { it.isNotEmpty() }
        if (words.any { it.startsWith(q) }) return true
        val compact = q.replace(separators, "")
        return compact.length > 1 && words.joinToString("") { it.take(1) }.startsWith(compact)
    }

    /** The side index's letter for [label]: A to Z without accents, "#" for anything else. */
    fun sectionOf(label: String): String {
        val first = normalize(label).firstOrNull() ?: return OTHER
        return if (first in 'a'..'z') first.uppercase() else OTHER
    }

    const val OTHER = "#"
    val INDEX: List<String> = ('A'..'Z').map { it.toString() } + OTHER
}
