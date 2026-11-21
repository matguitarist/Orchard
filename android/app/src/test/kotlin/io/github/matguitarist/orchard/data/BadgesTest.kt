package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** S-041: what the red counts add up. */
class BadgesTest {
    private val mail = BadgeKey("com.mail", 0)

    @Test fun eachNotificationCountsOneUnlessItCarriesANumber() {
        val counts = Badges.count(listOf(BadgeNote("com.mail", 0, 0), BadgeNote("com.mail", 0, 4), BadgeNote("com.chat", 0, 0)))
        assertEquals(5, counts[mail])
        assertEquals(1, counts[BadgeKey("com.chat", 0)])
    }

    @Test fun summariesOngoingAndDotlessChannelsDontCount() {
        val counts = Badges.count(
            listOf(
                BadgeNote("com.mail", 0, 0, groupSummary = true),
                BadgeNote("com.music", 0, 0, ongoing = true),
                BadgeNote("com.quiet", 0, 0, canShowBadge = false),
                BadgeNote("com.mail", 0, 0),
            ),
        )
        assertEquals(mapOf(mail to 1), counts)
    }

    @Test fun theWorkCopyOfAnAppHasItsOwnCount() {
        val counts = Badges.count(listOf(BadgeNote("com.mail", 0, 0), BadgeNote("com.mail", 10, 0), BadgeNote("com.mail", 10, 0)))
        assertEquals(1, counts[mail])
        assertEquals(2, counts[BadgeKey("com.mail", 10)])
    }

    @Test fun aFolderAddsUpItsApps() {
        val apps = listOf(AppKey("com.mail/.Main", 0), AppKey("com.chat/.Main", 0), AppKey("com.none/.Main", 0))
        val counts = mapOf(mail to 3, BadgeKey("com.chat", 0) to 2)
        assertEquals(5, Badges.folder(apps, counts))
    }
}
