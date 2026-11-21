package io.github.matguitarist.orchard.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** One event instance as the Calendar widget shows it (S-026). [begin] and [end] in epoch milliseconds. */
data class CalendarEvent(val title: String, val begin: Long, val end: Long, val allDay: Boolean, val color: Int)

/** What the Calendar widget knows: whether Orchard may read the calendar, and today's events left. */
data class CalendarToday(val access: Boolean, val events: List<CalendarEvent>) {
    companion object {
        val NoAccess = CalendarToday(false, emptyList())
    }
}

object CalendarDay {
    /**
     * Today's events that haven't ended at [now]: all-day ones first, then by start. Android stores all-day
     * instances at UTC midnights, so those are matched by date and not by instant.
     */
    fun upcoming(events: List<CalendarEvent>, now: Instant, zone: ZoneId): List<CalendarEvent> {
        val today = now.atZone(zone).toLocalDate()
        val dayEnd = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val nowMs = now.toEpochMilli()
        val allDay = events.filter { it.allDay && covers(it, today) }
        val timed = events.filter { !it.allDay && it.end > nowMs && it.begin < dayEnd }
        return allDay.sortedBy { it.title } + timed.sortedWith(compareBy({ it.begin }, { it.end }))
    }

    /**
     * The Large widget's month (S-047): [date]'s month in whole weeks starting on [firstDay], days outside the
     * month as null, so every row has seven cells.
     */
    fun month(date: LocalDate, firstDay: java.time.DayOfWeek): List<List<LocalDate?>> {
        val first = date.withDayOfMonth(1)
        val lead = (first.dayOfWeek.value - firstDay.value + 7) % 7
        val cells = List<LocalDate?>(lead) { null } + (0 until date.lengthOfMonth()).map { first.plusDays(it.toLong()) }
        return (cells + List((7 - cells.size % 7) % 7) { null }).chunked(7)
    }

    private fun covers(e: CalendarEvent, day: LocalDate): Boolean {
        val first = Instant.ofEpochMilli(e.begin).atZone(ZoneOffset.UTC).toLocalDate()
        // The end is exclusive: a one-day event ends at the next UTC midnight.
        val last = Instant.ofEpochMilli(e.end - 1).atZone(ZoneOffset.UTC).toLocalDate()
        return !day.isBefore(first) && !day.isAfter(last)
    }

    /** When the list must be read again even with no change: the next end among [events], or midnight. */
    fun nextChange(events: List<CalendarEvent>, now: Instant, zone: ZoneId): Instant {
        val midnight = now.atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant()
        val nowMs = now.toEpochMilli()
        val nextEnd = events.filter { !it.allDay && it.end > nowMs }.minOfOrNull { it.end }?.let(Instant::ofEpochMilli)
        return if (nextEnd != null && nextEnd < midnight) nextEnd else midnight
    }
}
