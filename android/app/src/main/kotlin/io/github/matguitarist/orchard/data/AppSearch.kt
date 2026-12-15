package io.github.matguitarist.orchard.data

import io.github.matguitarist.androidlib.shell.TextSearch

/**
 * App Library search (S-016): delegates to [TextSearch] in AndroidLib's `:shell` module.
 */
object AppSearch {
    fun normalize(text: String): String = TextSearch.normalize(text)
    fun matches(label: String, query: String): Boolean = TextSearch.matches(label, query)
    fun sectionOf(label: String): String = TextSearch.sectionOf(label)

    const val OTHER = TextSearch.OTHER
    val INDEX: List<String> = TextSearch.INDEX
}
