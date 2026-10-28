package io.github.origami019.meallens.ui.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.repository.MealRepository
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TodayUiState(
    val date: String,
    val entries: List<MealEntryEntity> = emptyList(),
    val totalKcal: Int = 0,
    val totalProtein: Double = 0.0,
    val totalFat: Double = 0.0,
    val totalCarb: Double = 0.0,
)

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val repository: MealRepository,
) : ViewModel() {
    private val date = LocalDate.now().toString()

    val uiState: StateFlow<TodayUiState> = repository.observeDay(date)
        .map { entries ->
            TodayUiState(
                date = date,
                entries = entries,
                totalKcal = entries.sumOf { it.kcal },
                totalProtein = entries.sumOf { it.proteinG },
                totalFat = entries.sumOf { it.fatG },
                totalCarb = entries.sumOf { it.carbG },
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = TodayUiState(date = date),
        )

    fun deleteEntry(id: String) {
        viewModelScope.launch {
            repository.deleteMeal(id)
        }
    }
}
