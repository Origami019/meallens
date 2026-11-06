package io.github.origami019.meallens.ui.feature.history

import io.github.origami019.meallens.data.repository.DayMark
import java.time.LocalDate
import java.time.YearMonth

data class HistoryCalendarCell(
    val date: LocalDate,
    val isToday: Boolean,
    val isFuture: Boolean,
    val hasMeals: Boolean,
    val hasWeight: Boolean,
)

/**
 * Builds a Monday-first six-row calendar (42 cells) so month switching does
 * not change the height of the grid.
 */
fun buildHistoryCalendarCells(
    month: YearMonth,
    today: LocalDate,
    marks: Map<LocalDate, DayMark>,
): List<HistoryCalendarCell?> {
    val firstDay = month.atDay(1)
    val leadingBlanks = firstDay.dayOfWeek.value - 1
    val monthDays = month.lengthOfMonth()
    return List(42) { index ->
        val day = index - leadingBlanks + 1
        if (day !in 1..monthDays) {
            null
        } else {
            val date = month.atDay(day)
            val mark = marks[date]
            HistoryCalendarCell(
                date = date,
                isToday = date == today,
                isFuture = date.isAfter(today),
                hasMeals = mark?.hasMeals == true,
                hasWeight = mark?.hasWeight == true,
            )
        }
    }
}
