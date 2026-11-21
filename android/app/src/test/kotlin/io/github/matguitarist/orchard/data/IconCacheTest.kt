package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class IconCacheTest {
    private var draws = 0
    private fun draw(name: String) = { draws++; name }
    private fun key(pkg: String, style: IconStyle = IconStyle(), dark: Boolean = false) =
        IconKey("app:$pkg/.Main#0", pkg, 0, IconKey.styleOf(style, dark))

    @Test fun theSameIconIsDrawnOnce() {
        val cache = IconCache<String>(10)
        cache.getOrPut(key("a"), draw("a"))
        cache.getOrPut(key("a"), draw("a"))
        assertEquals(1, draws)
    }

    @Test fun aSettingChangeDrawsAgainAndGoingBackDoesNot() {
        val cache = IconCache<String>(10)
        cache.getOrPut(key("a"), draw("a"))
        cache.getOrPut(key("a", IconStyle(look = IconLook.Tinted)), draw("a tinted"))
        cache.getOrPut(key("a", dark = true), draw("a dark"))
        assertEquals(3, draws)
        cache.getOrPut(key("a"), draw("a"))
        assertEquals(3, draws)
        // Every setting the renderer reads is in the key.
        val base = IconKey.styleOf(IconStyle(), false)
        for (other in listOf(IconStyle(shape = IconShape.Circle), IconStyle(pack = "p"), IconStyle(tint = 1), IconStyle(size = IconSize.Large), IconStyle(packFallback = PackFallback.OwnIcon))) {
            assertNotEquals(base, IconKey.styleOf(other, false))
        }
        assertNotEquals(base, IconKey.styleOf(IconStyle(), false, IconChoice("p", "d")))
    }

    @Test fun anUpdateDropsOnlyThatAppsIcons() {
        val cache = IconCache<String>(10)
        cache.getOrPut(key("a"), draw("a"))
        cache.getOrPut(key("a", dark = true), draw("a dark"))
        cache.getOrPut(key("b"), draw("b"))
        cache.invalidate("a")
        assertEquals(1, cache.size)
        cache.getOrPut(key("b"), draw("b"))
        cache.getOrPut(key("a"), draw("a"))
        assertEquals(4, draws)
    }

    @Test fun theLeastRecentlyUsedGoesFirst() {
        val cache = IconCache<String>(2)
        cache.getOrPut(key("a"), draw("a"))
        cache.getOrPut(key("b"), draw("b"))
        cache.getOrPut(key("a"), draw("a"))
        cache.getOrPut(key("c"), draw("c"))
        assertEquals(2, cache.size)
        cache.getOrPut(key("a"), draw("a"))
        assertEquals(3, draws)
        cache.getOrPut(key("b"), draw("b"))
        assertEquals(4, draws)
    }
}
