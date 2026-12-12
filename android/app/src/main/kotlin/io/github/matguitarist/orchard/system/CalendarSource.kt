package io.github.matguitarist.orchard.system

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import io.github.matguitarist.orchard.data.CalendarDay
import io.github.matguitarist.orchard.data.CalendarEvent
import io.github.matguitarist.orchard.data.CalendarToday
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.ZoneId

/**
 * Today's events for the Calendar widget (S-026), from CalendarContract once the person allows it. Reads again
 * when a calendar changes, when an event ends, at midnight, and when Orchard comes back.
 */
class CalendarSource(private val context: Context, private val scope: CoroutineScope) {
    private val _today = MutableStateFlow(CalendarToday.NoAccess)
    val today: StateFlow<CalendarToday> = _today

    private val wake = Channel<Unit>(Channel.CONFLATED)
    private var job: Job? = null
    private var observer: ContentObserver? = null

    fun hasAccess() = context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Starts reading, or reads again now; does nothing visible without access. */
    fun refresh() {
        if (!hasAccess()) {
            job?.cancel()
            job = null
            close()
            _today.value = CalendarToday.NoAccess
            return
        }
        if (observer == null) {
            observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) { wake.trySend(Unit) }
            }.also { context.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, it) }
        }
        if (job == null) {
            job = scope.launch {
                while (true) {
                    val zone = ZoneId.systemDefault()
                    val now = Instant.now()
                    val events = withContext(Dispatchers.IO) { runCatching { read(now, zone) }.getOrDefault(emptyList()) }
                    _today.value = CalendarToday(true, CalendarDay.upcoming(events, now, zone))
                    val wait = CalendarDay.nextChange(events, now, zone).toEpochMilli() - System.currentTimeMillis()
                    withTimeoutOrNull(wait.coerceAtLeast(1000L)) { wake.receive() }
                }
            }
        } else {
            wake.trySend(Unit)
        }
    }

    fun close() {
        observer?.let { context.contentResolver.unregisterContentObserver(it) }
        observer = null
    }

    /** Instances from yesterday to tomorrow: all-day ones sit at UTC midnights, a day off at most. */
    private fun read(now: Instant, zone: ZoneId): List<CalendarEvent> {
        val today = now.atZone(zone).toLocalDate()
        val from = today.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val to = today.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, from)
            ContentUris.appendId(it, to)
        }.build()
        val columns = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.DISPLAY_COLOR,
        )
        val selection = "${CalendarContract.Instances.VISIBLE} = 1 AND (${CalendarContract.Instances.STATUS} IS NULL OR ${CalendarContract.Instances.STATUS} != ${CalendarContract.Instances.STATUS_CANCELED})"
        val out = mutableListOf<CalendarEvent>()
        context.contentResolver.query(uri, columns, selection, null, CalendarContract.Instances.BEGIN)?.use { c ->
            while (c.moveToNext()) {
                out += CalendarEvent(c.getString(0).orEmpty(), c.getLong(1), c.getLong(2), c.getInt(3) == 1, c.getInt(4))
            }
        }
        return out
    }
}
