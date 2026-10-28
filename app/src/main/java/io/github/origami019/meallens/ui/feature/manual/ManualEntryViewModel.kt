package io.github.origami019.meallens.ui.feature.manual

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.repository.MealRepository
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ManualEntryError { REQUIRED, NUMBER, NOT_FOUND, SAVE_FAILED }

data class MealFormState(
    val mealType: MealType = MealType.LUNCH,
    val title: String = "",
    val kcalText: String = "",
    val proteinText: String = "",
    val fatText: String = "",
    val carbText: String = "",
    val recentMeals: List<MealEntryEntity> = emptyList(),
    val isEditing: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: ManualEntryError? = null,
)

@HiltViewModel
class ManualEntryViewModel @Inject constructor(
    private val repository: MealRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val editingId: String? = savedStateHandle.get<String>("entryId")
    private val date = LocalDate.now().toString()

    private val _state = MutableStateFlow(
        MealFormState(
            isEditing = editingId != null,
            isLoading = editingId != null,
        ),
    )
    val state: StateFlow<MealFormState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val recent = repository.recentMeals()
            _state.update { it.copy(recentMeals = recent) }
        }
        if (editingId != null) {
            loadEntry(editingId)
        }
    }

    fun applyRecent(entry: MealEntryEntity) = _state.update {
        it.copy(
            mealType = entry.mealType,
            title = entry.title,
            kcalText = entry.kcal.toString(),
            proteinText = formatNumber(entry.proteinG),
            fatText = formatNumber(entry.fatG),
            carbText = formatNumber(entry.carbG),
            error = null,
        )
    }

    fun onMealTypeChange(type: MealType) = _state.update {
        it.copy(mealType = type, error = null)
    }

    fun onTitleChange(value: String) = _state.update {
        it.copy(title = value, error = null)
    }

    fun onKcalChange(value: String) = _state.update {
        it.copy(kcalText = value.filter(Char::isDigit), error = null)
    }

    fun onProteinChange(value: String) = _state.update {
        it.copy(proteinText = value.filterNumeric(), error = null)
    }

    fun onFatChange(value: String) = _state.update {
        it.copy(fatText = value.filterNumeric(), error = null)
    }

    fun onCarbChange(value: String) = _state.update {
        it.copy(carbText = value.filterNumeric(), error = null)
    }

    fun clearError() = _state.update { it.copy(error = null) }

    fun save(onSaved: () -> Unit) {
        val current = _state.value
        val kcal = current.kcalText.toIntOrNull()
        if (current.title.isBlank() || current.kcalText.isBlank()) {
            _state.update { it.copy(error = ManualEntryError.REQUIRED) }
            return
        }
        if (kcal == null || kcal <= 0) {
            _state.update { it.copy(error = ManualEntryError.NUMBER) }
            return
        }
        val protein = parseOptional(current.proteinText)
        val fat = parseOptional(current.fatText)
        val carb = parseOptional(current.carbText)
        if (protein == null || fat == null || carb == null) {
            _state.update { it.copy(error = ManualEntryError.NUMBER) }
            return
        }

        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            try {
                val success = if (editingId != null) {
                    repository.updateManualMeal(
                        id = editingId,
                        mealType = current.mealType,
                        title = current.title,
                        kcal = kcal,
                        proteinG = protein,
                        fatG = fat,
                        carbG = carb,
                    )
                } else {
                    repository.addManualMeal(
                        date = date,
                        mealType = current.mealType,
                        title = current.title,
                        kcal = kcal,
                        proteinG = protein,
                        fatG = fat,
                        carbG = carb,
                    )
                    true
                }
                if (success) {
                    onSaved()
                } else {
                    _state.update { it.copy(error = ManualEntryError.NOT_FOUND) }
                }
            } catch (_: Exception) {
                _state.update { it.copy(error = ManualEntryError.SAVE_FAILED) }
            } finally {
                _state.update { it.copy(isSaving = false) }
            }
        }
    }

    private fun loadEntry(id: String) {
        viewModelScope.launch {
            val entry = repository.getEntry(id)
            _state.update { current ->
                if (entry == null) {
                    current.copy(
                        isLoading = false,
                        error = ManualEntryError.NOT_FOUND,
                    )
                } else {
                    current.copy(
                        mealType = entry.mealType,
                        title = entry.title,
                        kcalText = entry.kcal.toString(),
                        proteinText = formatNumber(entry.proteinG),
                        fatText = formatNumber(entry.fatG),
                        carbText = formatNumber(entry.carbG),
                        isLoading = false,
                    )
                }
            }
        }
    }

    private fun parseOptional(text: String): Double? =
        if (text.isBlank()) 0.0 else text.toDoubleOrNull()?.takeIf { it >= 0.0 }

    private fun formatNumber(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

    private fun String.filterNumeric(): String = filter { it.isDigit() || it == '.' }
}
