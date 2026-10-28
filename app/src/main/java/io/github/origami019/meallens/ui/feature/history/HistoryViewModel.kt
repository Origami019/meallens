package io.github.origami019.meallens.ui.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.repository.MealRepository
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HistoryUiState(
    val selectedDate: LocalDate,
    val isToday: Boolean,
    val entries: List<MealEntryEntity> = emptyList(),
    val totalKcal: Int = 0,
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val repository: MealRepository,
) : ViewModel() {
    private val today = LocalDate.now()
    private val selectedDate = MutableStateFlow(today)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HistoryUiState> = selectedDate
        .flatMapLatest { date ->
            repository.observeDay(date.toString()).map { entries ->
                HistoryUiState(
                    selectedDate = date,
                    isToday = date == today,
                    entries = entries,
                    totalKcal = entries.sumOf { it.kcal },
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HistoryUiState(selectedDate = today, isToday = true),
        )

    fun previousDay() {
        selectedDate.value = selectedDate.value.minusDays(1)
    }

    fun nextDay() {
        val next = selectedDate.value.plusDays(1)
        if (!next.isAfter(today)) {
            selectedDate.value = next
        }
    }

    fun goToday() {
        selectedDate.value = today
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
