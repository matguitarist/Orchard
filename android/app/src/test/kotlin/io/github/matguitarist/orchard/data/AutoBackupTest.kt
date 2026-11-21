package io.github.matguitarist.orchard.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoBackupTest {
    private val day = LocalDate.of(2026, 11, 21)

    @Test fun firstCopyIsDue() = assertTrue(AutoBackup.due(null, day))

    @Test fun dueAfterAWeek() {
        assertFalse(AutoBackup.due(day.minusDays(6), day))
        assertTrue(AutoBackup.due(day.minusDays(7), day))
        assertTrue(AutoBackup.due(day.minusDays(30), day))
    }

    @Test fun readsCopiesInBothLanguages() {
        assertEquals(day, AutoBackup.dateOf("Orchard Layout 2026-11-21.json"))
        assertEquals(day, AutoBackup.dateOf("Disposition Orchard 2026-11-21.json"))
        assertNull(AutoBackup.dateOf("Orchard Layout 2026-11-21 (1).json"))
        assertNull(AutoBackup.dateOf("Notes 2026-11-21.json"))
        assertNull(AutoBackup.dateOf("Orchard Layout 2026-13-40.json"))
    }

    @Test fun keepsTheNewestFourAndLeavesOtherFiles() {
        val names = listOf(
            "Orchard Layout 2026-10-24.json", "Disposition Orchard 2026-11-14.json", "Orchard Layout 2026-10-31.json",
            "Orchard Layout 2026-11-21.json", "Orchard Layout 2026-11-07.json", "Orchard Layout 2026-10-17.json", "photo.jpg",
        )
        assertEquals(listOf("Orchard Layout 2026-10-24.json", "Orchard Layout 2026-10-17.json"), AutoBackup.toDelete(names))
    }
}
