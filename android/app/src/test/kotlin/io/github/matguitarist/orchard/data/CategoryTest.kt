package io.github.matguitarist.orchard.data

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertEquals
import org.junit.Test

/** S-015: an app's category comes from the package map first, then its own ApplicationInfo.category. */
class CategoryTest {
    private val map = CategoryMap.parse(
        """
        {
          "com.example.mail": "productivity",
          "com.example.game": "games",
          "com.example.bad": "not-a-category"
        }
        """,
    )

    @Test fun thePackageMapWins() {
        assertEquals(Category.Productivity, map.of("com.example.mail", ApplicationInfo.CATEGORY_GAME))
        assertEquals(Category.Games, map.of("com.example.game", ApplicationInfo.CATEGORY_UNDEFINED))
    }

    @Test fun thenTheAppsOwnCategory() {
        assertEquals(Category.Travel, map.of("com.example.maps", ApplicationInfo.CATEGORY_MAPS))
        assertEquals(Category.Entertainment, map.of("com.example.video", ApplicationInfo.CATEGORY_VIDEO))
        assertEquals(Category.Social, map.of("com.example.chat", ApplicationInfo.CATEGORY_SOCIAL))
    }

    @Test fun elseOther() {
        assertEquals(Category.Other, map.of("com.example.unknown", ApplicationInfo.CATEGORY_UNDEFINED))
        // An unknown id in the map is skipped, not trusted.
        assertEquals(Category.Other, map.of("com.example.bad", ApplicationInfo.CATEGORY_UNDEFINED))
    }

    @Test fun theSharedMapParses() {
        val text = java.io.File("../../shared/categories.json").readText()
        val shared = CategoryMap.parse(text)
        assertEquals(Category.Travel, shared.of("com.google.android.apps.maps", ApplicationInfo.CATEGORY_UNDEFINED))
        // Every entry names a known category.
        val ids = Regex(""""[^"]+"\s*:\s*"([^"]+)"""").findAll(text).map { it.groupValues[1] }.toList()
        assertEquals(ids.size, ids.count { Category.fromId(it) != null })
    }
}
