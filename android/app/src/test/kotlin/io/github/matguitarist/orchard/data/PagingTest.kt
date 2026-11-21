package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PagingTest {
    @Test fun emptyListHasOnePage() = assertEquals(listOf(emptyList<Int>()), paginate(emptyList<Int>()))
    @Test fun fullPageStaysOne() = assertEquals(1, paginate((1..24).toList()).size)
    @Test fun overflowStartsANewPage() {
        val pages = paginate((1..25).toList())
        assertEquals(2, pages.size)
        assertEquals(listOf(25), pages[1])
    }
}
