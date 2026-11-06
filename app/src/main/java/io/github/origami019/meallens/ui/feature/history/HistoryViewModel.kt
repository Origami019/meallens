package io.github.origami019.meallens.ui.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.repository.HistoryRepository
import io.github.origami019.meallens.data.repository.MealRepository
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HistoryUiState(
    val selectedDate: LocalDate,
    val isToday: Boolean,
    val entries: List<MealEntryEntity> = emptyList(),
    val totalKcal: Int = 0,
    val displayedMonth: YearMonth = YearMonth.now(),
    val calendarCells: List<HistoryCalendarCell?> = emptyList(),
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val repository: MealRepository,
    private val historyRepository: HistoryRepository,
) : ViewModel() {
    private val today = LocalDate.now()
    private val selectedDate = MutableStateFlow(today)
    private val displayedMonth = MutableStateFlow(YearMonth.from(today))

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HistoryUiState> = combine(selectedDate, displayedMonth) { date, month ->
        date to month
    }
        .flatMapLatest { (date, month) ->
            combine(
                repository.observeDay(date.toString()),
                historyRepository.observeMarks(month.atDay(1), month.atEndOfMonth()),
            ) { entries, marks ->
                HistoryUiState(
                    selectedDate = date,
                    isToday = date == today,
                    entries = entries,
                    totalKcal = entries.sumOf { it.kcal },
                    displayedMonth = month,
                    calendarCells = buildHistoryCalendarCells(month, today, marks),
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HistoryUiState(
                selectedDate = today,
                isToday = true,
                displayedMonth = YearMonth.from(today),
                calendarCells = buildHistoryCalendarCells(
                    month = YearMonth.from(today),
                    today = today,
                    marks = emptyMap(),
                ),
            ),
        )

    fun selectDate(date: LocalDate) {
        if (date.isAfter(today)) return
        selectedDate.value = date
        displayedMonth.value = YearMonth.from(date)
    }

    fun previousMonth() {
        val month = displayedMonth.value.minusMonths(1)
        displayedMonth.value = month
        selectedDate.value = month.atDay(1)
    }

    fun nextMonth() {
        val month = displayedMonth.value.plusMonths(1)
        if (month.isAfter(YearMonth.from(today))) return
        displayedMonth.value = month
        selectedDate.value = if (month == YearMonth.from(today)) today else month.atDay(1)
    }

    fun goToday() {
        selectedDate.value = today
        displayedMonth.value = YearMonth.from(today)
    }

    fun deleteEntry(id: String) {
        viewModelScope.launch {
            repository.deleteMeal(id)
        }
    }

    fun restoreEntry(id: String) {
        viewModelScope.launch {
            repository.restoreMeal(id)
        }
    }
}
