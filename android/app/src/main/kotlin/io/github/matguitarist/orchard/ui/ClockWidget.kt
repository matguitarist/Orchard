package io.github.matguitarist.orchard.ui

import androidx.compose.runtime.compositionLocalOf
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.data.BuiltInWidget
import io.github.matguitarist.orchard.data.ClockHands
import io.github.matguitarist.orchard.data.WidgetSize
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import kotlinx.coroutines.delay
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** What one of Orchard's own widgets draws inside its frame (S-025). [clear]: no background, white ink. */
@Composable
fun BuiltInWidgetContent(widget: BuiltInWidget, size: WidgetSize, dark: Boolean, clear: Boolean, metrics: HomeMetrics, actions: HomeActions, modifier: Modifier) {
    when (widget) {
        BuiltInWidget.Clock -> ClockWidget(size, dark, clear, metrics, modifier)
        BuiltInWidget.Calendar -> {
            val today by actions.calendar.collectAsStateWithLifecycle()
            CalendarWidget(size, today, dark, clear, metrics, modifier)
        }
        BuiltInWidget.Battery -> BatteryWidget(size, dark, clear, metrics, modifier)
        BuiltInWidget.Photos -> {
            val photo by actions.widgetPhoto.collectAsStateWithLifecycle()
            PhotosWidget(photo, dark, clear, metrics, modifier)
        }
    }
}

/** Orchard's Clock (S-025): an analog dial in Small, the time in numbers with the date in Medium, and the dial over the date in Large (S-047). */
@Composable
fun ClockWidget(size: WidgetSize, dark: Boolean, clear: Boolean, metrics: HomeMetrics, modifier: Modifier) {
    val analog = size != WidgetSize.Medium
    val live = LocalWidgetsLive.current
    // The dial ticks every second; the numbers every minute; neither while hidden (a closed Today View).
    val now by produceState(LocalDateTime.now(), analog, live) {
        value = LocalDateTime.now()
        while (live) {
            val t = LocalDateTime.now()
            value = t
            delay(if (analog) 1000L - t.nano / 1_000_000 else (60 - t.second) * 1000L - t.nano / 1_000_000)
        }
    }
    val background = when {
        clear -> Color.Transparent
        dark -> Color(0xFF1C1C1E)
        else -> Color.White
    }
    val ink = if (dark || clear) Color.White else Color.Black
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val h24 = DateFormat.is24HourFormat(context)
    val timeFormat = remember(locale, h24) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, if (h24) "Hm" else "hm"), locale) }
    val dateFormat = remember(locale) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale) }
    val spoken = timeFormat.format(now) + ", " + dateFormat.format(now)
    Box(modifier.background(background).clearAndSetSemantics { contentDescription = spoken }) {
        if (size == WidgetSize.Small) {
            val measurer = rememberTextMeasurer(cacheSize = DIAL_TEXTS)
            Canvas(Modifier.fillMaxSize().padding((10 * metrics.scale).dp)) { drawDial(ClockHands.at(now.hour, now.minute, now.second), ink, dark || clear, measurer) }
        } else if (size != WidgetSize.Medium) {
            val s = metrics.scale
            val fontScale = LocalDensity.current.fontScale
            val measurer = rememberTextMeasurer(cacheSize = DIAL_TEXTS)
            Column(Modifier.fillMaxSize().padding((18 * s).dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                Canvas(Modifier.weight(1f).fillMaxWidth()) { drawDial(ClockHands.at(now.hour, now.minute, now.second), ink, dark || clear, measurer) }
                Text(
                    dateFormat.format(now).replaceFirstChar { it.titlecase(locale) },
                    maxLines = 1,
                    modifier = Modifier.padding(top = (12 * s).dp),
                    style = TextStyle(color = Accent, fontSize = (20 * s / fontScale).sp, fontWeight = FontWeight.SemiBold),
                )
            }
        } else {
            val s = metrics.scale
            val fontScale = LocalDensity.current.fontScale
            Column(Modifier.fillMaxSize().padding(horizontal = (18 * s).dp, vertical = (16 * s).dp), verticalArrangement = Arrangement.SpaceBetween) {
                Text(
                    dateFormat.format(now).uppercase(locale),
                    maxLines = 1,
                    style = TextStyle(color = Accent, fontSize = (14 * s / fontScale).sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
                )
                Text(
                    timeFormat.format(now),
                    maxLines = 1,
                    style = TextStyle(color = ink, fontSize = (64 * s / fontScale).sp, fontWeight = FontWeight.Light, letterSpacing = (-1.5).sp),
                )
            }
        }
    }
}

/** The Small dial: twelve numbers, minute ticks, the hour and minute hands, and an orange second hand. */
private fun DrawScope.drawDial(hands: ClockHands, ink: Color, dark: Boolean, measurer: TextMeasurer) {
    val r = min(size.width, size.height) / 2
    val c = Offset(size.width / 2, size.height / 2)
    // Minute ticks on the rim, stronger on the hours.
    for (i in 0 until 60) {
        val a = Math.toRadians(i * 6.0)
        val hourMark = i % 5 == 0
        val outer = r * 0.98f
        val inner = r * if (hourMark) 0.90f else 0.93f
        drawLine(
            ink.copy(alpha = if (hourMark) 0.9f else 0.35f),
            c + Offset((sin(a) * inner).toFloat(), (-cos(a) * inner).toFloat()),
            c + Offset((sin(a) * outer).toFloat(), (-cos(a) * outer).toFloat()),
            strokeWidth = r * if (hourMark) 0.025f else 0.012f,
        )
    }
    val numberStyle = TextStyle(color = ink, fontSize = (r * 0.19f).toSp(), fontWeight = FontWeight.Medium)
    for (n in 1..12) {
        val a = Math.toRadians(n * 30.0)
        val layout = measurer.measure(n.toString(), numberStyle)
        val at = c + Offset((sin(a) * r * 0.72f).toFloat(), (-cos(a) * r * 0.72f).toFloat())
        drawText(layout, topLeft = at - Offset(layout.size.width / 2f, layout.size.height / 2f))
    }
    fun hand(degrees: Float, length: Float, width: Float, color: Color, tail: Float = 0f) = rotate(degrees, c) {
        drawLine(color, c + Offset(0f, r * tail), c - Offset(0f, r * length), strokeWidth = r * width, cap = StrokeCap.Round)
    }
    hand(hands.hour, 0.5f, 0.07f, ink)
    hand(hands.minute, 0.78f, 0.05f, ink)
    hand(hands.second, 0.86f, 0.018f, Accent, tail = 0.16f)
    drawCircle(Accent, r * 0.045f, c)
    drawCircle(if (dark) Color.Black else Color.White, r * 0.018f, c)
}

/** The dial's twelve numbers, all kept measured: the default cache of 8 measured most of them again on every tick. */
private const val DIAL_TEXTS = 16

/** False where widgets are built but hidden (a closed Today View): their clocks stop ticking. */
val LocalWidgetsLive = compositionLocalOf { true }

/** The second hand and the date: the orange iOS's Clock uses, a common clock accent. */
private val Accent = Color(0xFFFF9500)
