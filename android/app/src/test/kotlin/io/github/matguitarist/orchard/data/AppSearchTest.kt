package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSearchTest {
    @Test fun ignoresCaseAndAccents() {
        assertTrue(AppSearch.matches("Écouteurs Pixel", "ecou"))
        assertTrue(AppSearch.matches("Paramètres", "PARAME"))
        assertTrue(AppSearch.matches("calculator", "Cal"))
    }

    @Test fun matchesTheStartOfEachWord() {
        assertTrue(AppSearch.matches("Boutique Amazon", "ama"))
        assertTrue(AppSearch.matches("Capital One Canada", "one"))
        assertTrue(AppSearch.matches("Booking.com", "com"))
        assertFalse(AppSearch.matches("Boutique Amazon", "azon"))
    }

    @Test fun matchesInitials() {
        assertTrue(AppSearch.matches("Google Maps", "gm"))
        assertFalse(AppSearch.matches("Google Maps", "mg"))
    }

    @Test fun emptyQueryMatchesEverything() {
        assertTrue(AppSearch.matches("Anything", "  "))
    }

    @Test fun sectionsAreLettersWithoutAccentsElseHash() {
        assertEquals("E", AppSearch.sectionOf("Écouteurs"))
        assertEquals("#", AppSearch.sectionOf("1Password"))
        assertEquals("#", AppSearch.sectionOf("Ωmega"))
        assertEquals(27, AppSearch.INDEX.size)
    }
}
