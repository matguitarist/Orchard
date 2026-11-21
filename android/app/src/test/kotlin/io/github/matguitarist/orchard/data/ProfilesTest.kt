package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfilesTest {
    private val profiles = Profiles(listOf(ProfileState(Profile.Work, 10, locked = true), ProfileState(Profile.Private, 11, false)), personalSerial = 0)

    @Test fun serialsNameTheirKind() {
        assertEquals(Profile.Work, profiles.kindOf(10))
        assertEquals(Profile.Private, profiles.kindOf(11))
        assertEquals(Profile.Personal, profiles.kindOf(0))
        assertEquals(10L, profiles.serialOf(Profile.Work))
    }

    @Test fun importsSkipAPausedWorkProfileAndThePrivateSpace() {
        assertEquals(0L, profiles.importSerialOf(Profile.Personal))
        assertNull(profiles.importSerialOf(Profile.Work))
        assertNull(profiles.importSerialOf(Profile.Private))
    }

    @Test fun rebindKeepsTheStackMembersThatBound() {
        val key = WidgetKey(1)
        val stack = Widget(-1, "a/.A", 0, WidgetSize.Small, stack = listOf(Widget(-1, "b/.B", 0, WidgetSize.Small), BuiltInWidget.Clock.widget(WidgetSize.Small)), shown = 2)
        val gone = WidgetKey(2)
        val layout = HomeLayout(1, listOf(HomeItem(key, Place.Cell(0, 0, 0)), HomeItem(gone, Place.Cell(0, 0, 2))),
            widgets = mapOf(key to stack, gone to Widget(-1, "c/.C", 0, WidgetSize.Small)))
        val (out, lost) = LayoutBackup.rebind(layout, listOf(key, gone)) { if (it.provider == "b/.B") 77 else null }
        assertEquals(2, lost)
        val w = out.widgets.getValue(key)
        assertEquals(listOf("b/.B", "orchard/clock"), w.members.map { it.provider })
        assertEquals(77, w.appWidgetId)
        assertEquals(1, w.shown)
        assertEquals(listOf(key), out.items.map { it.key })
    }
}
