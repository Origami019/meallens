package io.github.origami019.meallens.ui.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.local.WeightLogDao
import io.github.origami019.meallens.data.local.WeightLogEntity
import io.github.origami019.meallens.data.repository.MealRepository
import io.github.origami019.meallens.data.repository.ProfileRepository
import io.github.origami019.meallens.data.repository.WeeklyAdjustmentResult
import io.github.origami019.meallens.data.repository.WeeklyReviewRepository
import io.github.origami019.meallens.domain.review.WeeklyReview
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WeightTrendPoint(
    val date: LocalDate,
    val weightKg: Double?,
)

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
    val weightTrend: List<WeightTrendPoint> = emptyList(),
    val weeklyReview: WeeklyReview? = null,
    val hasProfile: Boolean = false,
    val isLoading: Boolean = true,
)

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val repository: MealRepository,
    private val profileRepository: ProfileRepository,
    private val weightLogDao: WeightLogDao,
    private val weeklyReviewRepository: WeeklyReviewRepository,
) : ViewModel() {
    private val date = LocalDate.now().toString()
    private val weeklyReview = MutableStateFlow<WeeklyReview?>(null)
    private val reviewMessageState = MutableStateFlow<String?>(null)

    val reviewMessage: StateFlow<String?> = reviewMessageState.asStateFlow()

    val uiState: StateFlow<TodayUiState> = combine(
        repository.observeDay(date),
        profileRepository.observeProfile(),
        profileRepository.observeTarget(date),
        weightLogDao.observeRange("0000-01-01", date),
        weeklyReview,
    ) { entries, profile, target, weights, review ->
        val todayWeight = weights.lastOrNull { it.date == date }
        val latestWeight = weights.maxByOrNull { it.date }
        val end = LocalDate.parse(date)
        val start = end.minusDays(6)
        val trendByDate = weights
            .filter { it.date in start.toString()..date }
            .groupBy { it.date }
            .mapValues { (_, values) -> values.maxByOrNull { it.createdAt }?.weightKg }
        val weightTrend = (0..6).map { offset ->
            val day = start.plusDays(offset.toLong())
            WeightTrendPoint(day, trendByDate[day.toString()])
        }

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
            weightTrend = weightTrend,
            weeklyReview = review,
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
            refreshWeeklyReview()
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
            refreshWeeklyReview()
        }
    }

    fun applyWeeklyReview() {
        val review = weeklyReview.value ?: return
        viewModelScope.launch {
            when (val result = weeklyReviewRepository.applyAdjustment(review)) {
                is WeeklyAdjustmentResult.Applied -> {
                    val appliedMessage = "目标已调整：明天起 ${result.targetKcal} kcal/天"
                    reviewMessageState.value = appliedMessage
                    weeklyReview.value = review.copy(
                        suggestedDeltaKcal = null,
                        message = appliedMessage,
                    )
                }
                is WeeklyAdjustmentResult.Failed -> {
                    reviewMessageState.value = result.message
                }
            }
        }
    }

    fun dismissReviewMessage() {
        reviewMessageState.value = null
    }

    private suspend fun refreshWeeklyReview() {
        weeklyReview.value = runCatching {
            weeklyReviewRepository.load(LocalDate.parse(date))
        }.getOrNull()
    }
}
