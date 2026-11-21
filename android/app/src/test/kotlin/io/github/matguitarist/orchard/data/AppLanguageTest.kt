package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test fun offersSystemEnglishAndFrench() {
        assertEquals(listOf(AppLanguage.System, AppLanguage.English, AppLanguage.French), AppLanguage.entries)
        assertEquals(listOf("", "en", "fr"), AppLanguage.entries.map { it.tag })
    }

    @Test fun readsWhatAndroidStores() {
        assertEquals(AppLanguage.System, AppLanguage.fromTags(""))
        assertEquals(AppLanguage.French, AppLanguage.fromTags("fr-CA"))
        assertEquals(AppLanguage.English, AppLanguage.fromTags("en-US,fr"))
        assertEquals(AppLanguage.System, AppLanguage.fromTags("de"))
    }
}
