package io.github.matguitarist.orchard.ui

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.CalendarEvent
import io.github.matguitarist.orchard.data.CalendarToday
import io.github.matguitarist.orchard.data.WidgetSize
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Orchard's Calendar (S-026): the weekday in red over the day's number, then today's events left. Small shows
 * the next one; Medium puts the date on the left and up to three events on the right; Large (S-047) shows the
 * month with today marked over the events. Without access it asks.
 */
@Composable
fun CalendarWidget(size: WidgetSize, today: CalendarToday, dark: Boolean, clear: Boolean, metrics: HomeMetrics, modifier: Modifier) {
    val s = metrics.scale
    val fs = LocalDensity.current.fontScale
    fun sp(v: Float) = (v * s / fs).sp
    val background = when {
        clear -> Color.Transparent
        dark -> Color(0xFF1C1C1E)
        else -> Color.White
    }
    val ink = if (dark || clear) Color.White else Color.Black
    val faint = ink.copy(alpha = 0.55f)
    val locale = LocalConfiguration.current.locales[0]
    // The date turns at midnight.
    val date by produceState(LocalDate.now()) {
        while (true) {
            val zone = ZoneId.systemDefault()
            val next = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            delay((next - System.currentTimeMillis()).coerceAtLeast(1000L))
            value = LocalDate.now()
        }
    }
    val weekday = remember(locale, date) { DateTimeFormatter.ofPattern("EEEE", locale).format(date).uppercase(locale) }
    val spokenDate = remember(locale, date) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale).format(date) }
    val context = LocalContext.current
    val timeFormat = remember(locale) { DateFormat.getTimeFormat(context) }
    val allDay = stringResource(R.string.calendar_all_day)
    fun timeOf(e: CalendarEvent) = if (e.allDay) allDay else timeFormat.format(java.util.Date(e.begin)) + " – " + timeFormat.format(java.util.Date(e.end))

    val shown = if (size == WidgetSize.Small) 1 else 3
    val events = today.events.take(shown)
    val more = today.events.size - events.size
    val empty = stringResource(if (today.access) R.string.calendar_no_events else R.string.calendar_allow)
    val spoken = buildList {
        add(spokenDate)
        if (today.events.isEmpty()) add(empty) else today.events.forEach { add(it.title + ", " + timeOf(it)) }
    }.joinToString(". ")

    @Composable
    fun DateBlock() = Column {
        Text(weekday, maxLines = 1, style = TextStyle(color = Red, fontSize = sp(12f), fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp))
        Text(date.dayOfMonth.toString(), maxLines = 1, style = TextStyle(color = ink, fontSize = sp(38f), fontWeight = FontWeight.Light, lineHeight = sp(40f)))
    }

    @Composable
    fun Event(e: CalendarEvent) = Row(Modifier.fillMaxWidth().height((34 * s).dp)) {
        Box(Modifier.width((3 * s).dp).fillMaxHeight().clip(RoundedCornerShape(50)).background(Color(e.color).copy(alpha = 1f)))
        Spacer(Modifier.width((6 * s).dp))
        Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxHeight()) {
            Text(e.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(color = ink, fontSize = sp(13f), fontWeight = FontWeight.SemiBold))
            Text(timeOf(e), maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(color = faint, fontSize = sp(12f)))
        }
    }

    @Composable
    fun Events(modifier: Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy((6 * s).dp)) {
        if (events.isEmpty()) {
            Text(empty, maxLines = 3, style = TextStyle(color = if (today.access) faint else Red, fontSize = sp(13f), fontWeight = FontWeight.Medium))
        } else {
            events.forEach { Event(it) }
            if (more > 0) Text(pluralStringResource(R.plurals.calendar_more, more, more), maxLines = 1, style = TextStyle(color = faint, fontSize = sp(12f)))
        }
    }

    @Composable
    fun Month(modifier: Modifier) {
        val firstDay = remember(locale) { java.time.temporal.WeekFields.of(locale).firstDayOfWeek }
        val weeks = remember(date, firstDay) { io.github.matguitarist.orchard.data.CalendarDay.month(date, firstDay) }
        val monthName = remember(locale, date) { DateTimeFormatter.ofPattern("LLLL", locale).format(date).uppercase(locale) }
        Column(modifier) {
            Text(monthName, maxLines = 1, style = TextStyle(color = Red, fontSize = sp(13f), fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp))
            Spacer(Modifier.height((6 * s).dp))
            Row(Modifier.fillMaxWidth()) {
                (0 until 7).forEach { i ->
                    val day = firstDay.plus(i.toLong())
                    Text(
                        day.getDisplayName(java.time.format.TextStyle.NARROW, locale), modifier = Modifier.weight(1f), maxLines = 1,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        style = TextStyle(color = faint, fontSize = sp(11f), fontWeight = FontWeight.SemiBold),
                    )
                }
            }
            weeks.forEach { week ->
                Row(Modifier.fillMaxWidth().height((22 * s).dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    week.forEach { day ->
                        Box(Modifier.weight(1f), contentAlignment = androidx.compose.ui.Alignment.Center) {
                            if (day == date) Box(Modifier.size((21 * s).dp).clip(androidx.compose.foundation.shape.CircleShape).background(Red))
                            if (day != null) Text(
                                day.dayOfMonth.toString(), maxLines = 1,
                                style = TextStyle(
                                    color = if (day == date) Color.White else ink, fontSize = sp(12f),
                                    fontWeight = if (day == date) FontWeight.Bold else FontWeight.Medium,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    Box(modifier.background(background).clearAndSetSemantics { contentDescription = spoken }.padding((14 * s).dp)) {
        if (size == WidgetSize.Large || size == WidgetSize.ExtraLarge) {
            Column(Modifier.fillMaxSize()) {
                Month(Modifier.fillMaxWidth())
                Spacer(Modifier.height((10 * s).dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.12f)))
                Spacer(Modifier.height((10 * s).dp))
                Events(Modifier.fillMaxWidth().weight(1f))
            }
        } else if (size == WidgetSize.Small) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                DateBlock()
                Events(Modifier.fillMaxWidth())
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                DateBlock()
                Spacer(Modifier.width((18 * s).dp))
                Events(Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

/** The weekday's red, a common calendar accent. */
private val Red = Color(0xFFFF3B30)
