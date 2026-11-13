package io.github.origami019.meallens.domain.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ReminderModelsTest {
    @Test
    fun defaultsAreDisabledWithExpectedTimes() {
        val settings = ReminderSettings()

        assertFalse(settings.breakfast.enabled)
        assertFalse(settings.lunch.enabled)
        assertFalse(settings.dinner.enabled)
        assertEquals("08:00", settings.breakfast.time.formatted())
        assertEquals("12:00", settings.lunch.time.formatted())
        assertEquals("18:30", settings.dinner.time.formatted())
    }

    @Test
    fun withEntryOnlyChangesOneMeal() {
        val settings = ReminderSettings().withEntry(
            ReminderType.LUNCH,
            ReminderEntry(enabled = true, time = ReminderTime(12, 45)),
        )

        assertEquals("12:45", settings.lunch.time.formatted())
        assertEquals("08:00", settings.breakfast.time.formatted())
        assertEquals("18:30", settings.dinner.time.formatted())
    }
}
