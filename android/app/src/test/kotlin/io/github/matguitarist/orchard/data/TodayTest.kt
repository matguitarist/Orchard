package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TodayTest {
    private val clock = BuiltInWidget.Clock.widget(WidgetSize.Medium)
    private val calendar = BuiltInWidget.Calendar.widget(WidgetSize.Medium)
    private val mail = Widget(42, "com.mail/.Inbox", 0, WidgetSize.Small)

    @Test fun theFirstTimeItHoldsClockAndCalendar() {
        assertNull(HomeLayout.Empty.today)
        assertEquals(listOf(clock, calendar), Today.widgets(HomeLayout.Empty))
    }

    @Test fun addPutsTheWidgetOnTop() = assertEquals(listOf(mail, clock, calendar), Today.add(HomeLayout.Empty, mail).today)

    @Test fun removeHandsBackTheWidget() {
        val (after, gone) = Today.remove(Today.add(HomeLayout.Empty, mail), 0)
        assertEquals(mail, gone)
        assertEquals(listOf(clock, calendar), after.today)
        // Removing everything keeps an empty Today View, not the first-time one.
        val empty = Today.remove(Today.remove(after, 0).first, 0).first
        assertEquals(emptyList<Widget>(), empty.today)
    }

    @Test fun moveKeepsTheOrder() = assertEquals(listOf(calendar, mail, clock), Today.move(Today.add(HomeLayout.Empty, mail), 2, 0).today)

    @Test fun itsWidgetIdsAreNotStale() {
        val layout = Today.add(HomeLayout.Empty, mail)
        assertEquals(listOf(7), WidgetCleanup.stale(intArrayOf(42, 7), layout))
    }

    @Test fun itTravelsInABackup() {
        val layout = Today.add(HomeLayout.Empty, mail)
        val json = LayoutBackup.encode(layout, LayoutBackup.Appearance(IconStyle(), 0.5f, NewApps.HomeScreen),
            refOf = { LayoutBackup.AppRef(it.component, Profile.Personal, it.packageName) }, profileOf = { Profile.Personal })
        val restored = LayoutBackup.restore(LayoutBackup.decode(json), emptyList(), { if (it == Profile.Personal) 0L else null })
        assertEquals(listOf("com.mail/.Inbox", "orchard/clock", "orchard/calendar"), restored.layout.today?.map { it.provider })
    }

    @Test fun rowsPairsAdjacentSmallWidgets() {
        val s1 = BuiltInWidget.Clock.widget(WidgetSize.Small)
        val s2 = BuiltInWidget.Calendar.widget(WidgetSize.Small)
        val s3 = BuiltInWidget.Battery.widget(WidgetSize.Small)
        val rows = Today.rows(listOf(s1, s2, clock, s3, mail, s1))
        assertEquals(listOf(listOf(0, 1), listOf(2), listOf(3, 4), listOf(5)), rows.map { r -> r.map { it.index } })
    }
}
