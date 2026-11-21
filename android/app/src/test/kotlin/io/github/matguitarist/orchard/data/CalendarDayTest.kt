package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class CalendarDayTest {
    private val zone = ZoneId.of("America/Toronto")
    private fun at(h: Int, m: Int = 0, day: Int = 21) = LocalDateTime.of(2026, 11, day, h, m).atZone(zone).toInstant().toEpochMilli()
    private fun utcMidnight(day: Int) = LocalDateTime.of(2026, 11, day, 0, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private fun timed(title: String, from: Long, to: Long) = CalendarEvent(title, from, to, false, 0)
    private val now = Instant.ofEpochMilli(at(10))

    @Test fun endedEventsGoAndTheRestSortByStart() {
        val events = listOf(timed("Lunch", at(12), at(13)), timed("Standup", at(9), at(9, 30)), timed("Review", at(9, 30), at(10, 30)))
        assertEquals(listOf("Review", "Lunch"), CalendarDay.upcoming(events, now, zone).map { it.title })
    }

    @Test fun tomorrowsEventsWaitForTomorrow() {
        val events = listOf(timed("Tomorrow", at(9, day = 22), at(10, day = 22)), timed("Late", at(23), at(23, 30)))
        assertEquals(listOf("Late"), CalendarDay.upcoming(events, now, zone).map { it.title })
    }

    @Test fun allDayEventsMatchByDateAndComeFirst() {
        // Stored at UTC midnights: Nov 21 00:00Z is still Nov 20 in Toronto, but the event is on the 21st.
        val events = listOf(
            timed("Lunch", at(12), at(13)),
            CalendarEvent("Birthday", utcMidnight(21), utcMidnight(22), true, 0),
            CalendarEvent("Yesterday", utcMidnight(20), utcMidnight(21), true, 0),
        )
        assertEquals(listOf("Birthday", "Lunch"), CalendarDay.upcoming(events, now, zone).map { it.title })
    }

    @Test fun theListIsReadAgainAtTheNextEndOrMidnight() {
        val events = listOf(timed("Review", at(9, 30), at(10, 30)), timed("Lunch", at(12), at(13)))
        assertEquals(Instant.ofEpochMilli(at(10, 30)), CalendarDay.nextChange(events, now, zone))
        assertEquals(Instant.ofEpochMilli(at(0, day = 22)), CalendarDay.nextChange(emptyList(), now, zone))
    }
}
