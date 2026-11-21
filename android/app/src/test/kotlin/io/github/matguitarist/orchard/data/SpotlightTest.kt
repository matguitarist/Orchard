package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotlightTest {
    private val apps = listOf("Maps", "Google Maps", "Météo", "Messages", "Camera")
    private val contacts = listOf(ContactHit(1, "a", "Marie Côté"), ContactHit(2, "b", "Paul Martin"), ContactHit(3, "c", "Zoé"))
    private val settings = listOf(SettingsPage("wifi", "Wi‑Fi"), SettingsPage("display", "Display"), SettingsPage("battery", "Battery"))

    @Test fun appsThenContactsThenSettings() {
        val r = Spotlight.search("ma", apps, { it }, contacts, settings)
        // "Maps" starts with the query, so it comes before "Google Maps"; "Martin" is a word's start.
        assertEquals(listOf("Maps", "Google Maps"), r.apps)
        assertEquals(listOf("Marie Côté", "Paul Martin"), r.contacts.map { it.name })
        assertTrue(r.settings.isEmpty())
    }

    @Test fun accentsAreIgnored() {
        assertEquals(listOf("Météo"), Spotlight.search("meteo", apps, { it }, contacts, settings).apps)
        assertEquals(listOf("Marie Côté"), Spotlight.search("cote", apps, { it }, contacts, settings).contacts.map { it.name })
        assertEquals(listOf("Zoé"), Spotlight.search("zoe", apps, { it }, contacts, settings).contacts.map { it.name })
    }

    @Test fun settingsPagesAreFoundByName() =
        assertEquals(listOf("battery"), Spotlight.search("bat", apps, { it }, contacts, settings).settings.map { it.action })

    @Test fun aBlankQueryFindsNothing() = assertTrue(Spotlight.search("  ", apps, { it }, contacts, settings).isEmpty)

    @Test fun suggestionsAreTheFourOpenedLast() {
        val keys = (1..6).map { AppKey("p$it/.A", 0) }
        val launches = keys.mapIndexed { i, k -> k to LaunchStats(1, i * 10L) }.toMap() - keys[0]
        assertEquals(listOf(keys[5], keys[4], keys[3], keys[2]), Spotlight.suggestions(keys, { it }, launches))
    }

    @Test fun onlyTheTopRightQuarterOpensTheShade() {
        assertTrue(Spotlight.opensShade(900f, 100f, 1000f, 2000f))
        assertFalse(Spotlight.opensShade(100f, 100f, 1000f, 2000f))
        assertFalse(Spotlight.opensShade(900f, 1000f, 1000f, 2000f))
    }
}
