package io.github.origami019.meallens.ui.feature.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.MealPlanEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.local.PlanSource
import io.github.origami019.meallens.data.repository.PlanAdoptResult
import io.github.origami019.meallens.data.repository.PlanLoadResult
import io.github.origami019.meallens.data.repository.PlanRepository
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PlanUiState(
    val date: String = LocalDate.now().toString(),
    val plans: List<MealPlanEntity> = emptyList(),
    val target: DailyTargetEntity? = null,
    val source: PlanSource? = null,
    val isLoading: Boolean = true,
    val isGenerating: Boolean = false,
    val error: String? = null,
    val selectedMeal: MealType? = null,
    val optionIndex: Map<MealType, Int> = emptyMap(),
    val detail: MealPlanEntity? = null,
    val pendingAdopt: MealPlanEntity? = null,
    val snackbar: String? = null,
    val undoPlanId: Long? = null,
    val undoEntryId: String? = null,
    val undoReplacedPlanId: Long? = null,
    val undoReplacedEntryId: String? = null,
    val showRegenerateConfirm: Boolean = false,
) {
    val visibleMeals: List<MealType>
        get() = selectedMeal?.let { listOf(it) }
            ?: listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER)

    fun optionsFor(mealType: MealType): List<MealPlanEntity> =
        plans.filter { it.mealType == mealType }.sortedBy { it.optionIndex }

    fun visibleOption(mealType: MealType): MealPlanEntity? {
        val options = optionsFor(mealType)
        if (options.isEmpty()) return null
        val index = (optionIndex[mealType] ?: 0).coerceIn(0, options.lastIndex)
        return options[index]
    }

    fun adoptedFor(mealType: MealType): MealPlanEntity? =
        plans.firstOrNull { it.mealType == mealType && it.adoptedEntryId != null }
}

@HiltViewModel
class PlanViewModel @Inject constructor(
    private val repository: PlanRepository,
) : ViewModel() {
    private val today = LocalDate.now()
    private val _uiState = MutableStateFlow(PlanUiState())
    val uiState: StateFlow<PlanUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load(force: Boolean = false) {
        val current = _uiState.value
        _uiState.value = current.copy(
            isLoading = !force,
            isGenerating = force,
            error = null,
        )
        viewModelScope.launch {
            when (val result = repository.loadOrGenerate(current.date, force)) {
                is PlanLoadResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        plans = result.plans,
                        target = result.target,
                        source = result.source,
                        isLoading = false,
                        isGenerating = false,
                        error = null,
                        optionIndex = result.plans
                            .groupBy { it.mealType }
                            .mapValues { (_, options) ->
                                options.firstOrNull { it.adoptedEntryId != null }?.optionIndex ?: 0
                            },
                    )
                }
                is PlanLoadResult.Failure -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        isGenerating = false,
                        error = result.message,
                    )
                }
            }
        }
    }

    fun requestRefresh() {
        val state = _uiState.value
        if (state.isGenerating || state.isLoading) return
        if (state.plans.isEmpty()) {
            load(force = true)
            return
        }
        _uiState.value = state.copy(showRegenerateConfirm = true)
    }

    fun dismissRegenerate() {
        _uiState.value = _uiState.value.copy(showRegenerateConfirm = false)
    }

    fun confirmRegenerate() {
        if (_uiState.value.isGenerating) return
        _uiState.value = _uiState.value.copy(showRegenerateConfirm = false)
        load(force = true)
    }

    fun shiftDate(days: Long) {
        val date = LocalDate.parse(_uiState.value.date).plusDays(days).toString()
        _uiState.value = _uiState.value.copy(
            date = date,
            plans = emptyList(),
            source = null,
            showRegenerateConfirm = false,
            selectedMeal = null,
            optionIndex = emptyMap(),
            detail = null,
            error = null,
        )
        load()
    }

    fun goToday() {
        if (_uiState.value.date == today.toString()) return
        _uiState.value = _uiState.value.copy(
            date = today.toString(),
            plans = emptyList(),
            optionIndex = emptyMap(),
        )
        load()
    }

    fun selectMeal(mealType: MealType?) {
        _uiState.value = _uiState.value.copy(selectedMeal = mealType)
    }

    fun swap(mealType: MealType) {
        val options = _uiState.value.optionsFor(mealType)
        if (options.size < 2) return
        val next = ((_uiState.value.optionIndex[mealType] ?: 0) + 1) % options.size
        _uiState.value = _uiState.value.copy(
            optionIndex = _uiState.value.optionIndex + (mealType to next),
        )
    }

    fun showDetail(plan: MealPlanEntity) {
        _uiState.value = _uiState.value.copy(detail = plan)
    }

    fun dismissDetail() {
        _uiState.value = _uiState.value.copy(detail = null)
    }

    fun requestAdopt(plan: MealPlanEntity) {
        _uiState.value = _uiState.value.copy(pendingAdopt = plan)
    }

    fun dismissAdopt() {
        _uiState.value = _uiState.value.copy(pendingAdopt = null)
    }

    fun confirmAdopt() {
        val plan = _uiState.value.pendingAdopt ?: return
        _uiState.value = _uiState.value.copy(pendingAdopt = null)
        viewModelScope.launch {
            when (val result = repository.adopt(plan)) {
                is PlanAdoptResult.Adopted -> {
                    _uiState.value = _uiState.value.copy(
                        snackbar = "已记录「${plan.title}」，可在今日页查看",
                        undoPlanId = plan.id,
                        undoEntryId = result.entryId,
                        undoReplacedPlanId = result.replacedPlanId,
                        undoReplacedEntryId = result.replacedEntryId,
                    )
                    load()
                }
                PlanAdoptResult.AlreadyAdopted -> {
                    _uiState.value = _uiState.value.copy(snackbar = "这份方案已经记录过了")
                    load()
                }
                is PlanAdoptResult.Failure -> {
                    _uiState.value = _uiState.value.copy(snackbar = result.message)
                }
            }
        }
    }

    fun undoAdopt() {
        val state = _uiState.value
        val planId = state.undoPlanId ?: return
        val entryId = state.undoEntryId ?: return
        _uiState.value = state.copy(
            undoPlanId = null,
            undoEntryId = null,
            undoReplacedPlanId = null,
            undoReplacedEntryId = null,
        )
        viewModelScope.launch {
            repository.undoAdopt(
                planId = planId,
                entryId = entryId,
                restorePlanId = state.undoReplacedPlanId,
                restoreEntryId = state.undoReplacedEntryId,
            )
            _uiState.value = _uiState.value.copy(snackbar = "已撤销这份记录")
            load()
        }
    }

    fun undoAdopt(planId: Long, entryId: String) {
        val state = _uiState.value
        if (state.undoPlanId == planId && state.undoEntryId == entryId) {
            undoAdopt()
            return
        }
        viewModelScope.launch {
            repository.undoAdopt(planId, entryId)
            _uiState.value = _uiState.value.copy(snackbar = "已撤销这份记录")
            load()
        }
    }

    fun consumeSnackbar() {
        _uiState.value = _uiState.value.copy(snackbar = null)
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
