package io.github.matguitarist.orchard.data

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/** S-063: One UI's Apps screen. */
class AppsListTest {
    private data class A(val name: String, val profile: Profile = Profile.Personal) {
        val key = AppKey("com.${name.hashCode().toUInt()}/.Main", 0)
    }

    @Test fun frenchAccentsSortAsLetters() {
        val sorted = AppsList.sorted(listOf("Zoom", "Éditeur", "école", "Agenda", "ebook").map(::A), Locale.FRENCH) { it.name }
        assertEquals(listOf("Agenda", "ebook", "école", "Éditeur", "Zoom"), sorted.map { it.name })
    }

    @Test fun eachTabHasItsProfilesAppsWithoutHiddenOnes() {
        val mail = A("Mail"); val maps = A("Maps"); val slack = A("Slack", Profile.Work)
        val all = listOf(mail, maps, slack)
        val tabs = AppsList.tabs(listOf(ProfileState(Profile.Work, 10, locked = false)))
        assertEquals(listOf(Profile.Personal, Profile.Work), tabs.map { it.profile })
        assertEquals(listOf(mail), AppsList.of(all, tabs[0], setOf(maps.key), { it.key }, { it.profile }))
        assertEquals(listOf(slack), AppsList.of(all, tabs[1], emptySet(), { it.key }, { it.profile }))
        assertEquals(listOf(Profile.Personal), AppsList.tabs(emptyList()).map { it.profile })
    }

    @Test fun pagesHoldAGridEach() {
        assertEquals(listOf(24, 24, 2), AppsList.pages((1..50).toList(), 24).map { it.size })
        assertEquals(listOf(emptyList<Int>()), AppsList.pages(emptyList<Int>(), 24))
    }
}
