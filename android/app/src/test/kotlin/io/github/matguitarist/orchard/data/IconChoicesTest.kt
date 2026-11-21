package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Test

class IconChoicesTest {
    private val gmail = "com.google.android.gm/com.google.android.gm.ConversationListActivityGmail"
    private val maps = "com.google.android.apps.maps/com.google.android.maps.MapsActivity"
    private val choices = mapOf(gmail to IconChoice("pack.b", "mail_blue"))

    @Test fun thePerAppChoiceBeatsThePack() {
        val style = IconStyle(pack = "pack.a")
        assertEquals(IconSource.Chosen(IconChoice("pack.b", "mail_blue")), IconSource.of(gmail, style, choices))
        assertEquals(IconSource.FromPack("pack.a"), IconSource.of(maps, style, choices))
    }

    @Test fun theChoiceSurvivesAPackChange() {
        for (pack in listOf("pack.a", "pack.c", null)) {
            assertEquals(IconSource.Chosen(IconChoice("pack.b", "mail_blue")), IconSource.of(gmail, IconStyle(pack = pack), choices))
        }
        assertEquals(IconSource.Own, IconSource.of(maps, IconStyle(pack = null), choices))
    }

    @Test fun storedChoicesRoundTrip() {
        val stored = choices.mapValues { IconChoices.encode(it.value) } + (maps to "broken")
        assertEquals(choices, IconChoices.decode(stored))
    }
}
