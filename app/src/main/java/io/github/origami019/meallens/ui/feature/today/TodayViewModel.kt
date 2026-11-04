package io.github.origami019.meallens.ui.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.local.WeightLogDao
import io.github.origami019.meallens.data.local.WeightLogEntity
import io.github.origami019.meallens.data.repository.MealRepository
import io.github.origami019.meallens.data.repository.ProfileRepository
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TodayUiState(
    val date: String,
    val entries: List<MealEntryEntity> = emptyList(),
    val totalKcal: Int = 0,
    val totalProtein: Double = 0.0,
    val totalFat: Double = 0.0,
    val totalCarb: Double = 0.0,
    val targetKcal: Int? = null,
    val targetProteinG: Int? = null,
    val targetFatG: Int? = null,
    val targetCarbG: Int? = null,
    val weightTodayKg: Double? = null,
    val weightLatestKg: Double? = null,
    val hasProfile: Boolean = false,
    val isLoading: Boolean = true,
)

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val repository: MealRepository,
    private val profileRepository: ProfileRepository,
    private val weightLogDao: WeightLogDao,
) : ViewModel() {
    private val date = LocalDate.now().toString()

    val uiState: StateFlow<TodayUiState> = combine(
        repository.observeDay(date),
        profileRepository.observeProfile(),
        profileRepository.observeTarget(date),
        weightLogDao.observeRange("0000-01-01", date),
    ) { entries, profile, target, weights ->
        val todayWeight = weights.lastOrNull { it.date == date }
        val latestWeight = weights.maxByOrNull { it.date }

        TodayUiState(
            date = date,
            entries = entries,
            totalKcal = entries.sumOf { it.kcal },
            totalProtein = entries.sumOf { it.proteinG },
            totalFat = entries.sumOf { it.fatG },
            totalCarb = entries.sumOf { it.carbG },
            targetKcal = target?.kcalTarget,
            targetProteinG = target?.proteinG,
            targetFatG = target?.fatG,
            targetCarbG = target?.carbG,
            weightTodayKg = todayWeight?.weightKg,
            weightLatestKg = latestWeight?.weightKg,
            hasProfile = profile != null,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState(date = date),
    )

    init {
        viewModelScope.launch {
            profileRepository.ensureTodayTarget(date)
        }
    }

    fun deleteEntry(id: String) {
        viewModelScope.launch {
            repository.deleteMeal(id)
        }
    }

    fun saveWeight(weightKg: Double) {
        viewModelScope.launch {
            val existing = weightLogDao.getByDate(date)
            weightLogDao.upsert(
                WeightLogEntity(
                    id = existing?.id ?: 0,
                    date = date,
                    weightKg = weightKg,
                    note = existing?.note,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                ),
            )
        }
    }
}
