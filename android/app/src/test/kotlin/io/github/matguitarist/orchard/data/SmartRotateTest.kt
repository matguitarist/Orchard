package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmartRotateTest {
    private val hour = 60 * 60 * 1000L
    private val now = 100 * hour
    private val stack = Widget(1, "com.music/.Player", 0, WidgetSize.Medium,
        stack = listOf(BuiltInWidget.Calendar.widget(WidgetSize.Medium), Widget(2, "com.mail/.Inbox", 0, WidgetSize.Medium)),
        shown = 0, smartRotate = true)

    @Test fun anEventWithinTheHourShowsTheCalendar() = assertEquals(1, SmartRotate.pick(stack, now + hour / 2, mapOf("com.mail" to now - 60_000), now))

    @Test fun anEventLaterLeavesItToTheAppsOpened() = assertEquals(2, SmartRotate.pick(stack, now + 3 * hour, mapOf("com.mail" to now - 60_000, "com.music" to now - hour), now))

    @Test fun appsOpenedLongAgoLeaveItAsItIs() = assertNull(SmartRotate.pick(stack, null, mapOf("com.mail" to now - 3 * hour), now))

    @Test fun offItNeverTurns() = assertNull(SmartRotate.pick(stack.copy(smartRotate = false), now + 60_000, mapOf("com.mail" to now), now))

    @Test fun applyTurnsOnlyTheStacksWithItOn() {
        val key = WidgetKey(1)
        val other = WidgetKey(2)
        val layout = HomeLayout(1, listOf(HomeItem(key, Place.Cell(0, 0, 0)), HomeItem(other, Place.Cell(0, 0, 2))),
            widgets = mapOf(key to stack, other to stack.copy(smartRotate = false)))
        val out = SmartRotate.apply(layout, now + 60_000, emptyMap(), now)
        assertEquals(1, out.widgets.getValue(key).shown)
        assertEquals(0, out.widgets.getValue(other).shown)
    }

    @Test fun lastOpenedKeepsTheLatestPerPackage() {
        val launches = mapOf(AppKey("com.mail/.A", 0) to LaunchStats(3, 10), AppKey("com.mail/.A", 10) to LaunchStats(1, 20))
        assertEquals(mapOf("com.mail" to 20L), SmartRotate.lastOpened(launches))
    }

    @Test fun theSwitchTravelsInABackup() {
        val key = WidgetKey(1)
        val layout = HomeLayout(1, listOf(HomeItem(key, Place.Cell(0, 0, 0))), widgets = mapOf(key to stack))
        val json = LayoutBackup.encode(layout, LayoutBackup.Appearance(IconStyle(), 0.5f, NewApps.HomeScreen),
            refOf = { LayoutBackup.AppRef(it.component, Profile.Personal, it.packageName) }, profileOf = { Profile.Personal })
        assertEquals(true, LayoutBackup.decode(json).layout.widgets.values.single().smartRotate)
    }
}
