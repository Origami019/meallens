package io.github.origami019.meallens.ui.feature.camera

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.origami019.meallens.data.image.MealImageProcessor
import io.github.origami019.meallens.data.image.ProcessedMealImage
import io.github.origami019.meallens.data.local.EntrySource
import io.github.origami019.meallens.data.local.EntryStatus
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.repository.MealRepository
import io.github.origami019.meallens.domain.ai.AppError
import io.github.origami019.meallens.domain.ai.VisionAnalysis
import io.github.origami019.meallens.domain.ai.VisionAnalyzer
import io.github.origami019.meallens.domain.ai.VisionOutcome
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CameraUiState(
    val isProcessing: Boolean = false,
    val image: ProcessedMealImage? = null,
    val error: String? = null,
    val mealType: MealType = defaultMealType(),
    val isAnalyzing: Boolean = false,
    val analysis: VisionAnalysis? = null,
    val analysisError: String? = null,
    val draft: VisionDraft? = null,
    val isSaving: Boolean = false,
    val saveError: String? = null,
    val savedEntryId: String? = null,
    val saveMessage: String? = null,
)

private fun defaultMealType(now: LocalTime = LocalTime.now()): MealType = when {
    now.hour < 10 -> MealType.BREAKFAST
    now.hour < 15 -> MealType.LUNCH
    now.hour < 21 -> MealType.DINNER
    else -> MealType.SNACK
}

@HiltViewModel
class CameraViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val processor: MealImageProcessor,
    private val analyzer: VisionAnalyzer,
    private val repository: MealRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    fun processCapture(file: File) {
        if (_uiState.value.isProcessing) return
        viewModelScope.launch {
            _uiState.value = CameraUiState(isProcessing = true)
            try {
                val image = withContext(Dispatchers.IO) { processor.process(file) }
                _uiState.value = CameraUiState(image = image)
            } catch (error: Exception) {
                _uiState.value = CameraUiState(
                    error = error.message ?: "图片处理失败，请重试",
                )
            } finally {
                file.delete()
            }
        }
    }

    fun processGallery(uri: Uri) {
        if (_uiState.value.isProcessing) return
        viewModelScope.launch {
            _uiState.value = CameraUiState(isProcessing = true)
            try {
                val image = withContext(Dispatchers.IO) { processor.process(context, uri) }
                _uiState.value = CameraUiState(image = image)
            } catch (error: Exception) {
                _uiState.value = CameraUiState(
                    error = error.message ?: "图片处理失败，请重试",
                )
            }
        }
    }

    fun onMealTypeChange(mealType: MealType) {
        _uiState.value = _uiState.value.copy(mealType = mealType, analysisError = null)
    }

    fun analyze() {
        val current = _uiState.value
        val image = current.image ?: return
        if (current.isAnalyzing) return

        viewModelScope.launch {
            _uiState.value = current.copy(
                isAnalyzing = true,
                analysisError = null,
                saveError = null,
                savedEntryId = null,
                saveMessage = null,
            )
            try {
                val dataUrl = withContext(Dispatchers.IO) {
                    val bytes = image.uploadFile.readBytes()
                    "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
                }
                when (val outcome = analyzer.analyze(dataUrl, current.mealType)) {
                    is VisionOutcome.Success -> {
                        _uiState.value = _uiState.value.copy(
                            isAnalyzing = false,
                            analysis = outcome.analysis,
                            draft = VisionDraft.from(outcome.analysis),
                            analysisError = null,
                        )
                    }

                    VisionOutcome.NotFood -> {
                        _uiState.value = _uiState.value.copy(
                            isAnalyzing = false,
                            analysis = null,
                            draft = null,
                            analysisError = "这看起来不是食物，请换一张照片。",
                        )
                    }
                }
            } catch (error: AppError) {
                _uiState.value = _uiState.value.copy(
                    isAnalyzing = false,
                    analysisError = error.displayMessage,
                )
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(
                    isAnalyzing = false,
                    analysisError = error.message ?: "识别失败，请重试",
                )
            }
        }
    }

    fun onDishNameChange(value: String) {
        updateDraft { it.withDishName(value) }
    }

    fun onItemNameChange(itemId: String, value: String) {
        updateDraft { it.withItemName(itemId, value) }
    }

    fun onItemGramsChange(itemId: String, value: String) {
        val normalized = value.replace(',', '.')
        if (normalized.length > 6) return
        if (normalized.count { it == '.' } > 1) return
        if (normalized.any { !it.isDigit() && it != '.' }) return
        updateDraft { it.withItemGrams(itemId, normalized) }
    }

    fun removeItem(itemId: String) {
        val current = _uiState.value
        if (current.isSaving || current.savedEntryId != null) return
        val draft = current.draft ?: return
        if (draft.items.size <= 1) return
        _uiState.value = current.copy(draft = draft.withoutItem(itemId), saveError = null)
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving || state.savedEntryId != null) return
        val draft = state.draft ?: return
        val image = state.image ?: return
        val validationError = draft.validationError()
        if (validationError != null) {
            _uiState.value = state.copy(saveError = validationError)
            return
        }

        val entryId = UUID.randomUUID().toString()
        val photoDir = File(context.filesDir, "meal_photos")
        var savedPhoto: File? = null
        var savedThumb: File? = null

        _uiState.value = state.copy(isSaving = true, saveError = null)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    photoDir.mkdirs()
                    val photoFile = File(photoDir, "${entryId}_photo.jpg")
                    val thumbFile = File(photoDir, "${entryId}_thumb.jpg")
                    savedPhoto = photoFile
                    savedThumb = thumbFile
                    image.previewFile.copyTo(photoFile, overwrite = true)
                    image.thumbFile.copyTo(thumbFile, overwrite = true)

                    val now = System.currentTimeMillis()
                    val entry = MealEntryEntity(
                        id = entryId,
                        eatenAt = now,
                        localDate = LocalDate.now().toString(),
                        mealType = state.mealType,

                        source = EntrySource.PHOTO,
                        status = EntryStatus.CONFIRMED,
                        photoPath = photoFile.absolutePath,
                        thumbPath = thumbFile.absolutePath,
                        title = draft.dishName.trim(),
                        kcal = draft.totalKcal,
                        kcalLow = draft.editedRangeLow,
                        kcalHigh = draft.editedRangeHigh,
                        proteinG = draft.proteinG,
                        fatG = draft.fatG,
                        carbG = draft.carbG,
                        confidence = draft.confidence,
                        createdAt = now,
                        updatedAt = now,
                    )
                    repository.addPhotoMeal(entry, draft.toFoodItems(entryId))
                }

                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    savedEntryId = entryId,
                    saveMessage = "已记录 · 可在记录页撤销",
                    saveError = null,
                )
            } catch (error: Exception) {
                runCatching { savedPhoto?.delete() }
                runCatching { savedThumb?.delete() }
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    saveError = error.message ?: "保存失败，请重试",
                )
            }
        }
    }

    fun undoSave() {
        val state = _uiState.value
        val entryId = state.savedEntryId ?: return
        viewModelScope.launch {
            try {
                repository.deleteMeal(entryId)
                _uiState.value = _uiState.value.copy(
                    savedEntryId = null,
                    saveMessage = "已撤销",
                )
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(
                    saveError = error.message ?: "撤销失败，请到记录页删除",
                )
            }
        }
    }

    fun consumeSaveMessage() {
        _uiState.value = _uiState.value.copy(saveMessage = null)
    }

    fun clearAnalysis() {
        _uiState.value = _uiState.value.copy(
            analysis = null,
            draft = null,
            analysisError = null,
            saveError = null,
            savedEntryId = null,
            saveMessage = null,
        )
    }

    fun setError(message: String) {
        _uiState.value = _uiState.value.copy(error = message)
    }

    fun clear() {
        val image = _uiState.value.image
        image?.let {
            viewModelScope.launch(Dispatchers.IO) {
                it.uploadFile.delete()
                it.previewFile.delete()
                it.thumbFile.delete()
            }
        }
        _uiState.value = CameraUiState()
    }

    private fun updateDraft(transform: (VisionDraft) -> VisionDraft) {
        val current = _uiState.value
        if (current.isSaving || current.savedEntryId != null) return
        val draft = current.draft ?: return
        _uiState.value = current.copy(draft = transform(draft), saveError = null)
    }
}
