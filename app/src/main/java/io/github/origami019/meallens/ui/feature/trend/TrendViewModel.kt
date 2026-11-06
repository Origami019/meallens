package io.github.origami019.meallens.ui.feature.trend

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.origami019.meallens.data.repository.TrendRepository
import io.github.origami019.meallens.domain.trend.TrendData
import io.github.origami019.meallens.domain.trend.TrendWindow
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class TrendViewModel @Inject constructor(
    private val repository: TrendRepository,
) : ViewModel() {
    private val today = LocalDate.now()
    private val window = MutableStateFlow(TrendWindow.WEEK)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<TrendData> = window
        .flatMapLatest { repository.observe(it, today) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyTrend(TrendWindow.WEEK),
        )

    fun setWindow(value: TrendWindow) {
        window.value = value
    }

    private fun emptyTrend(value: TrendWindow) = TrendData(
        window = value,
        days = emptyList(),
        targetKcal = null,
        targetProteinG = null,
        weightChangeKg = null,
        averageKcal = null,
        recordedDays = 0,
        proteinHitDays = 0,
        hasAnyWeight = false,
        hasAnyMeals = false,
    )
}
