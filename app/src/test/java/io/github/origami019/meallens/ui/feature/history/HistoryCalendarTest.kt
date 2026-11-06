package io.github.origami019.meallens.ui.feature.history

import io.github.origami019.meallens.data.repository.DayMark
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryCalendarTest {
    private val today = LocalDate.of(2026, 11, 5)

    @Test
    fun `month grid starts on monday and has six rows`() {
        val cells = buildHistoryCalendarCells(
            month = YearMonth.of(2026, 11),
            today = today,
            marks = emptyMap(),
        )

        assertEquals(42, cells.size)
        // 2026-11-01 is Sunday, so the first six cells are blank.
        repeat(6) { index -> assertNull(cells[index]) }
        assertEquals(LocalDate.of(2026, 11, 1), cells[6]?.date)
        assertEquals(today, cells[10]?.date)
    }

    @Test
    fun `marks and today are mapped onto the correct dates`() {
        val cells = buildHistoryCalendarCells(
            month = YearMonth.of(2026, 11),
            today = today,
            marks = mapOf(
                LocalDate.of(2026, 11, 4) to DayMark(hasMeals = true, hasWeight = false),
                today to DayMark(hasMeals = false, hasWeight = true),
            ),
        )

        val fourth = cells.first { it?.date == LocalDate.of(2026, 11, 4) }!!
        val fifth = cells.first { it?.date == today }!!
        assertTrue(fourth.hasMeals)
        assertEquals(false, fourth.hasWeight)
        assertTrue(fifth.hasWeight)
        assertEquals(false, fifth.hasMeals)
        assertTrue(fifth.isToday)
        assertTrue(cells.first { it?.date == LocalDate.of(2026, 11, 6) }!!.isFuture)
    }

    @Test
    fun `cells only contain dates from the displayed month`() {
        val cells = buildHistoryCalendarCells(
            month = YearMonth.of(2026, 2),
            today = today,
            marks = emptyMap(),
        )

        val dates = cells.mapNotNull { it?.date }
        assertEquals(28, dates.size)
        assertTrue(dates.all { YearMonth.from(it) == YearMonth.of(2026, 2) })
    }
}
