package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLibraryTest {
    private val day = 86_400_000L
    private val now = 1_000 * day
    private fun key(name: String) = AppKey("com.example.$name/.Main", 0)
    private fun app(name: String, category: Category, installedDaysAgo: Long = 400) = LibraryApp(key(name), category, now - installedDaysAgo * day)

    @Test fun suggestionsAreTheAppsOpenedLast() {
        val apps = listOf("a", "b", "c", "d", "e").map { app(it, Category.Other) }
        val launches = mapOf(
            key("a") to LaunchStats(9, now - 50), key("b") to LaunchStats(1, now - 10), key("c") to LaunchStats(1, now - 40),
            key("d") to LaunchStats(1, now - 30), key("e") to LaunchStats(1, now - 20),
        )
        val tiles = AppLibrary.tiles(apps, launches, now)
        assertEquals(LibraryTile(LibraryGroup.Suggestions, listOf(key("b"), key("e"), key("d"), key("c"))), tiles.first())
    }

    @Test fun noLaunchesMeansNoSuggestions() {
        val tiles = AppLibrary.tiles(listOf(app("a", Category.Games)), emptyMap(), now)
        assertEquals(listOf(LibraryTile(LibraryGroup.Of(Category.Games), listOf(key("a")))), tiles)
    }

    @Test fun recentlyAddedIsNewestFirstWithinThirtyDays() {
        val apps = listOf(app("old", Category.Other, 31), app("new", Category.Other, 1), app("week", Category.Other, 7))
        val tiles = AppLibrary.tiles(apps, emptyMap(), now)
        assertEquals(LibraryTile(LibraryGroup.RecentlyAdded, listOf(key("new"), key("week"))), tiles.first())
    }

    @Test fun categoriesUsedMostComeFirstAndTheirAppsByUse() {
        val apps = listOf(app("chess", Category.Games), app("go", Category.Games), app("mail", Category.Productivity), app("cards", Category.Games))
        val launches = mapOf(key("mail") to LaunchStats(5, now - 100), key("go") to LaunchStats(2, now - 300))
        val tiles = AppLibrary.tiles(apps, launches, now).filter { it.group is LibraryGroup.Of }
        assertEquals(listOf(LibraryGroup.Of(Category.Productivity), LibraryGroup.Of(Category.Games)), tiles.map { it.group })
        assertEquals(listOf(key("go"), key("chess"), key("cards")), tiles[1].apps)
    }

    @Test fun unusedCategoriesKeepTheirOrder() {
        val apps = listOf(app("t", Category.Travel), app("u", Category.Utilities), app("s", Category.Social))
        val groups = AppLibrary.tiles(apps, emptyMap(), now).map { it.group }
        assertEquals(listOf(Category.Utilities, Category.Social, Category.Travel).map { LibraryGroup.Of(it) }, groups)
    }

    private fun inProfile(name: String, profile: Profile, serial: Long, installedDaysAgo: Long = 400) =
        LibraryApp(AppKey("com.example.$name/.Main", serial), Category.Social, now - installedDaysAgo * day, profile)

    @Test fun workAndPrivateAppsGetTheirOwnTilesAtTheEnd() {
        val apps = listOf(app("a", Category.Social), inProfile("w", Profile.Work, 10), inProfile("p", Profile.Private, 11))
        val profiles = listOf(ProfileState(Profile.Work, 10, false), ProfileState(Profile.Private, 11, false))
        val tiles = AppLibrary.tiles(apps, emptyMap(), now, profiles)
        assertEquals(
            listOf(
                LibraryTile(LibraryGroup.Of(Category.Social), listOf(key("a"))),
                LibraryTile(LibraryGroup.OfProfile(Profile.Work), listOf(AppKey("com.example.w/.Main", 10))),
                LibraryTile(LibraryGroup.OfProfile(Profile.Private), listOf(AppKey("com.example.p/.Main", 11))),
            ),
            tiles,
        )
    }

    @Test fun aLockedPrivateSpaceShowsALockedTileWithNoApps() {
        val tiles = AppLibrary.tiles(listOf(app("a", Category.Social)), emptyMap(), now, listOf(ProfileState(Profile.Private, 11, true)))
        assertEquals(LibraryTile(LibraryGroup.OfProfile(Profile.Private), emptyList(), locked = true), tiles.last())
    }

    @Test fun privateAppsAreNeverSuggestedOrRecentlyAdded() {
        val p = inProfile("p", Profile.Private, 11, installedDaysAgo = 1)
        val w = inProfile("w", Profile.Work, 10, installedDaysAgo = 1)
        val launches = mapOf(p.key to LaunchStats(5, now), w.key to LaunchStats(1, now - 5))
        val tiles = AppLibrary.tiles(listOf(p, w), launches, now)
        assertEquals(listOf(w.key), tiles.first { it.group == LibraryGroup.Suggestions }.apps)
        assertEquals(listOf(w.key), tiles.first { it.group == LibraryGroup.RecentlyAdded }.apps)
    }

    @Test fun uninstalledAppsAreNotSuggested() {
        val tiles = AppLibrary.tiles(listOf(app("a", Category.Other)), mapOf(key("gone") to LaunchStats(3, now)), now)
        assertEquals(listOf(LibraryGroup.Of(Category.Other)), tiles.map { it.group })
    }
}
