package io.github.matguitarist.orchard.data

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryChoicesTest {
    private val map = CategoryMap(mapOf("com.spotify.music" to Category.Entertainment))

    @Test fun theOwnersChoiceWinsOverTheMapAndTheManifest() {
        val chosen = mapOf("com.spotify.music" to Category.Health, "com.example.game" to Category.Reading)
        assertEquals(Category.Health, map.of("com.spotify.music", ApplicationInfo.CATEGORY_AUDIO, chosen))
        assertEquals(Category.Reading, map.of("com.example.game", ApplicationInfo.CATEGORY_GAME, chosen))
    }

    @Test fun withoutAChoiceTheGuessStays() {
        assertEquals(Category.Entertainment, map.of("com.spotify.music", ApplicationInfo.CATEGORY_UNDEFINED))
        assertEquals(Category.Games, map.of("com.example.game", ApplicationInfo.CATEGORY_GAME))
    }

    @Test fun aChoiceIsKeptByPackageSoItSurvivesAnUpdate() {
        // What an update can change (the version, the manifest's category) isn't part of the key.
        val stored = CategoryChoices.decode(mapOf("com.example.game" to "travel"))
        assertEquals(Category.Travel, map.of("com.example.game", ApplicationInfo.CATEGORY_GAME, stored))
        assertEquals(Category.Travel, map.of("com.example.game", ApplicationInfo.CATEGORY_PRODUCTIVITY, stored))
    }

    @Test fun unknownStoredIdsAreSkipped() {
        assertEquals(mapOf("a" to Category.Games), CategoryChoices.decode(mapOf("a" to "games", "b" to "someday")))
    }
}
