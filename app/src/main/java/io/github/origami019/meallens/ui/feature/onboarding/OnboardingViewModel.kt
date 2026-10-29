package io.github.origami019.meallens.ui.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.origami019.meallens.data.local.ActivityLevel
import io.github.origami019.meallens.data.local.BodyMeasurementDao
import io.github.origami019.meallens.data.local.BodyMeasurementEntity
import io.github.origami019.meallens.data.local.DailyTargetDao
import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.DiningMode
import io.github.origami019.meallens.data.local.Pace
import io.github.origami019.meallens.data.local.Sex
import io.github.origami019.meallens.data.local.UserProfileDao
import io.github.origami019.meallens.data.local.UserProfileEntity
import io.github.origami019.meallens.domain.nutrition.BlockReason
import io.github.origami019.meallens.domain.nutrition.FatLossCalculator
import io.github.origami019.meallens.domain.nutrition.NutritionProfile
import io.github.origami019.meallens.domain.nutrition.NutritionResult
import java.io.Serializable
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray

enum class OnboardingField {
    BIRTH_YEAR,
    HEIGHT,
    WEIGHT,
    WAIST,
    HIP,
    CHEST,
    BODY_FAT,
    TARGET_WEIGHT,
}

data class OnboardingUiState(
    val step: Int = 0,
    val sex: Sex? = null,
    val birthYear: String = "",
    val heightCm: String = "",
    val currentWeightKg: String = "",
    val waistCm: String = "",
    val hipCm: String = "",
    val chestCm: String = "",
    val bodyFatPct: String = "",
    val targetWeightKg: String = "",
    val pace: Pace = Pace.STANDARD,
    val activityLevel: ActivityLevel = ActivityLevel.LIGHT,
    val allergies: Set<String> = emptySet(),
    val dislikes: String = "",
    val diningMode: DiningMode = DiningMode.OUTSIDE,
    val maxPrepMin: Int = 30,
    val cookingSkill: String = "BEGINNER",
    val isEditing: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null,
    val fieldErrors: Map<OnboardingField, String> = emptyMap(),
    val isSaving: Boolean = false,
    val result: NutritionResult.Success? = null,
)

private data class OnboardingDraft(
    val step: Int,
    val sex: Sex?,
    val birthYear: String,
    val heightCm: String,
    val currentWeightKg: String,
    val waistCm: String,
    val hipCm: String,
    val chestCm: String,
    val bodyFatPct: String,
    val targetWeightKg: String,
    val pace: Pace,
    val activityLevel: ActivityLevel,
    val allergies: List<String>,
    val dislikes: String,
    val diningMode: DiningMode,
    val maxPrepMin: Int,
    val cookingSkill: String,
    val isEditing: Boolean,
) : Serializable

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val userProfileDao: UserProfileDao,
    private val dailyTargetDao: DailyTargetDao,
    private val bodyMeasurementDao: BodyMeasurementDao,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val currentYear = LocalDate.now().year
    private val _state = MutableStateFlow(OnboardingUiState())
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()

    init {
        val draft = savedStateHandle.get<OnboardingDraft>(DRAFT_KEY)
        if (draft != null) {
            _state.value = draft.toState()
        } else {
            viewModelScope.launch {
                loadExistingProfile()
            }
        }

        viewModelScope.launch {
            _state.collect { current ->
                if (!current.isLoading && current.result == null) {
                    savedStateHandle[DRAFT_KEY] = current.toDraft()
                }
            }
        }
    }

    fun onSexChange(sex: Sex) = _state.update {
        it.copy(sex = sex, error = null)
    }

    fun onBirthYearChange(value: String) = _state.update {
        it.copy(
            birthYear = value.filter(Char::isDigit).take(4),
            fieldErrors = it.fieldErrors - OnboardingField.BIRTH_YEAR,
            error = null,
        )
    }

    fun onHeightChange(value: String) = _state.update {
        it.copy(
            heightCm = value.filterDecimal(),
            fieldErrors = it.fieldErrors - OnboardingField.HEIGHT,
            error = null,
        )
    }

    fun onCurrentWeightChange(value: String) = _state.update {
        it.copy(
            currentWeightKg = value.filterDecimal(),
            fieldErrors = it.fieldErrors - OnboardingField.WEIGHT,
            error = null,
        )
    }

    fun onWaistChange(value: String) = _state.update {
        it.copy(
            waistCm = value.filterDecimal(),
            fieldErrors = it.fieldErrors - OnboardingField.WAIST,
            error = null,
        )
    }

    fun onHipChange(value: String) = _state.update {
        it.copy(
            hipCm = value.filterDecimal(),
            fieldErrors = it.fieldErrors - OnboardingField.HIP,
            error = null,
        )
    }

    fun onChestChange(value: String) = _state.update {
        it.copy(
            chestCm = value.filterDecimal(),
            fieldErrors = it.fieldErrors - OnboardingField.CHEST,
            error = null,
        )
    }

    fun onBodyFatChange(value: String) = _state.update {
        it.copy(
            bodyFatPct = value.filterDecimal(),
            fieldErrors = it.fieldErrors - OnboardingField.BODY_FAT,
            error = null,
        )
    }

    fun onTargetWeightChange(value: String) = _state.update {
        it.copy(
            targetWeightKg = value.filterDecimal(),
            fieldErrors = it.fieldErrors - OnboardingField.TARGET_WEIGHT,
            error = null,
        )
    }

    fun onPaceChange(pace: Pace) = _state.update { it.copy(pace = pace, error = null) }

    fun onActivityChange(level: ActivityLevel) =
        _state.update { it.copy(activityLevel = level, error = null) }

    fun toggleAllergy(allergy: String) = _state.update {
        val next = if (allergy in it.allergies) it.allergies - allergy else it.allergies + allergy
        it.copy(allergies = next, error = null)
    }

    fun onDislikesChange(value: String) = _state.update { it.copy(dislikes = value, error = null) }

    fun onDiningModeChange(mode: DiningMode) =
        _state.update { it.copy(diningMode = mode, error = null) }

    fun onMaxPrepChange(minutes: Int) = _state.update { it.copy(maxPrepMin = minutes) }

    fun onCookingSkillChange(skill: String) =
        _state.update { it.copy(cookingSkill = skill) }

    fun clearError() = _state.update { it.copy(error = null, fieldErrors = emptyMap()) }

    fun next() {
        val current = _state.value
        val fieldErrors = validateFields(current)
        val generalError = validateGeneral(current)
        if (fieldErrors.isNotEmpty() || generalError != null) {
            _state.update { it.copy(fieldErrors = fieldErrors, error = generalError) }
            return
        }
        if (current.step < 6) {
            _state.update { it.copy(step = current.step + 1, error = null) }
        } else {
            finish()
        }
    }

    fun back() {
        _state.update { it.copy(step = (it.step - 1).coerceAtLeast(0), error = null) }
    }

    private fun validateFields(state: OnboardingUiState): Map<OnboardingField, String> {
        val errors = mutableMapOf<OnboardingField, String>()
        when (state.step) {
            0 -> {
                val age = ageOf(state.birthYear)
                when {
                    state.birthYear.isBlank() -> errors[OnboardingField.BIRTH_YEAR] = "请输入出生年份"
                    age == null || age !in 18..75 ->
                        errors[OnboardingField.BIRTH_YEAR] = "仅支持 18–75 岁成年人"
                }
            }

            1 -> {
                val height = state.heightCm.toDoubleOrNull()
                val weight = state.currentWeightKg.toDoubleOrNull()
                if (height == null || height !in 120.0..230.0) {
                    errors[OnboardingField.HEIGHT] = "请输入 120–230 cm 的身高"
                }
                if (weight == null || weight !in 30.0..250.0) {
                    errors[OnboardingField.WEIGHT] = "请输入 30–250 kg 的体重"
                }
            }

            2 -> validateMeasurements(state, errors)

            3 -> {
                val current = state.currentWeightKg.toDoubleOrNull()
                val target = state.targetWeightKg.toDoubleOrNull()
                val height = state.heightCm.toDoubleOrNull()
                if (target == null) {
                    errors[OnboardingField.TARGET_WEIGHT] = "请输入目标体重"
                } else if (current != null && target >= current) {
                    errors[OnboardingField.TARGET_WEIGHT] = "目标体重需要低于当前体重"
                } else if (height != null && target / ((height / 100) * (height / 100)) < 18.5) {
                    errors[OnboardingField.TARGET_WEIGHT] = "目标 BMI 不能低于 18.5"
                }
            }
        }
        return errors
    }

    private fun validateMeasurements(
        state: OnboardingUiState,
        errors: MutableMap<OnboardingField, String>,
    ) {
        val waist = state.waistCm.toDoubleOrNull()
        val hip = state.hipCm.toDoubleOrNull()
        val chest = state.chestCm.toDoubleOrNull()
        val bodyFat = state.bodyFatPct.toDoubleOrNull()
        if (state.waistCm.isNotBlank() && (waist == null || waist !in 40.0..200.0)) {
            errors[OnboardingField.WAIST] = "腰围请输入 40–200 cm"
        }
        if (state.hipCm.isNotBlank() && (hip == null || hip !in 50.0..200.0)) {
            errors[OnboardingField.HIP] = "臀围请输入 50–200 cm"
        }
        if (state.chestCm.isNotBlank() && (chest == null || chest !in 50.0..200.0)) {
            errors[OnboardingField.CHEST] = "胸围请输入 50–200 cm"
        }
        if (state.bodyFatPct.isNotBlank() && (bodyFat == null || bodyFat !in 3.0..60.0)) {
            errors[OnboardingField.BODY_FAT] = "体脂率请输入 3–60%"
        }
    }

    private fun validateGeneral(state: OnboardingUiState): String? {
        if (state.step == 0 && state.sex == null) return "请选择性别"
        if (state.step == 3) {
            val current = state.currentWeightKg.toDoubleOrNull()
            val height = state.heightCm.toDoubleOrNull()
            if (current != null && height != null) {
                val bmi = current / ((height / 100) * (height / 100))
                if (bmi in 18.5..20.0 && state.pace != Pace.GENTLE) {
                    return "当前 BMI 偏低，只能选择温和节奏"
                }
            }
        }
        return null
    }

    private fun finish() {
        val current = _state.value
        val sex = current.sex ?: return
        val age = ageOf(current.birthYear) ?: return
        val height = current.heightCm.toDoubleOrNull() ?: return
        val weight = current.currentWeightKg.toDoubleOrNull() ?: return
        val target = current.targetWeightKg.toDoubleOrNull() ?: return
        val bodyFat = current.bodyFatPct.toDoubleOrNull()?.takeIf { it in 3.0..60.0 }

        val profile = NutritionProfile(
            sex = sex,
            age = age,
            heightCm = height,
            currentWeightKg = weight,
            targetWeightKg = target,
            bodyFatPct = bodyFat,
            activityLevel = current.activityLevel,
            pace = current.pace,
            mealSplit = listOf(30, 40, 30),
        )
        when (val result = FatLossCalculator.calculate(profile)) {
            is NutritionResult.Blocked -> {
                _state.update { it.copy(error = blockMessage(result.reason)) }
            }

            is NutritionResult.Success -> {
                _state.update { it.copy(isSaving = true, error = null) }
                viewModelScope.launch {
                    try {
                        saveProfile(profile, current, result)
                        savedStateHandle.remove<OnboardingDraft>(DRAFT_KEY)
                        _state.update { it.copy(isSaving = false, result = result) }
                    } catch (_: Exception) {
                        _state.update {
                            it.copy(isSaving = false, error = "保存失败，请重试")
                        }
                    }
                }
            }
        }
    }

    private suspend fun saveProfile(
        profile: NutritionProfile,
        state: OnboardingUiState,
        result: NutritionResult.Success,
    ) {
        val now = System.currentTimeMillis()
        val existing = userProfileDao.get()
        val dislikes = state.dislikes
            .split(',', '，')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        userProfileDao.upsert(
            UserProfileEntity(
                id = 1,
                sex = profile.sex,
                birthYear = currentYear - profile.age,
                heightCm = profile.heightCm,
                currentWeightKg = profile.currentWeightKg,
                targetWeightKg = profile.targetWeightKg,
                bodyFatPct = profile.bodyFatPct,
                activityLevel = profile.activityLevel,
                pace = profile.pace,
                allergiesJson = JSONArray(state.allergies.toList()).toString(),
                dislikesJson = JSONArray(dislikes).toString(),
                maxPrepMin = state.maxPrepMin,
                cookingSkill = state.cookingSkill,
                mealSplitJson = "[30,40,30]",
                units = "METRIC",
                calorieAdjustmentKcal = 0,
                dayStartHour = 0,
                diningMode = state.diningMode,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            ),
        )
        dailyTargetDao.upsert(
            DailyTargetEntity(
                date = LocalDate.now().toString(),
                bmr = result.bmr,
                tdee = result.tdee,
                deficitKcal = result.effectiveDeficitKcal,
                kcalTarget = result.targetKcal,
                proteinG = result.proteinG,
                fatG = result.fatG,
                carbG = result.carbG,
                fiberG = result.fiberG,
                splitJson = "[30,40,30]",
                rateKgWeek = result.rateKgPerWeek,
                formulaVersion = result.formulaVersion,
                source = "FORMULA",
                createdAt = now,
            ),
        )

        val waist = state.waistCm.toDoubleOrNull()
        val hip = state.hipCm.toDoubleOrNull()
        val chest = state.chestCm.toDoubleOrNull()
        val bodyFat = state.bodyFatPct.toDoubleOrNull()?.takeIf { it in 3.0..60.0 }
        if (waist != null || hip != null || chest != null || bodyFat != null) {
            bodyMeasurementDao.insert(
                BodyMeasurementEntity(
                    date = LocalDate.now().toString(),
                    waistCm = waist,
                    hipCm = hip,
                    chestCm = chest,
                    bodyFatPct = bodyFat,
                    createdAt = now,
                ),
            )
        }
    }

    private suspend fun loadExistingProfile() {
        val profile = userProfileDao.get()
        if (profile == null) {
            _state.update { it.copy(isLoading = false) }
            return
        }
        val latest = bodyMeasurementDao.latest()
        _state.update {
            it.copy(
                sex = profile.sex,
                birthYear = profile.birthYear.toString(),
                heightCm = format(profile.heightCm),
                currentWeightKg = format(profile.currentWeightKg),
                waistCm = latest?.waistCm?.let(::format) ?: "",
                hipCm = latest?.hipCm?.let(::format) ?: "",
                chestCm = latest?.chestCm?.let(::format) ?: "",
                bodyFatPct = (latest?.bodyFatPct ?: profile.bodyFatPct)?.let(::format) ?: "",
                targetWeightKg = format(profile.targetWeightKg),
                pace = profile.pace,
                activityLevel = profile.activityLevel,
                allergies = parseArray(profile.allergiesJson).toSet(),
                dislikes = parseArray(profile.dislikesJson).joinToString("、"),
                diningMode = profile.diningMode,
                maxPrepMin = profile.maxPrepMin,
                cookingSkill = profile.cookingSkill,
                isEditing = true,
                isLoading = false,
            )
        }
    }

    private fun ageOf(birthYear: String): Int? =
        birthYear.toIntOrNull()?.let { currentYear - it }

    private fun blockMessage(reason: BlockReason): String = when (reason) {
        BlockReason.AGE_OUT_OF_RANGE -> "仅支持 18–75 岁成年人"
        BlockReason.HEIGHT_OUT_OF_RANGE -> "身高超出支持范围"
        BlockReason.WEIGHT_OUT_OF_RANGE -> "体重超出支持范围"
        BlockReason.TARGET_WEIGHT_OUT_OF_RANGE -> "目标体重超出支持范围"
        BlockReason.BMI_TOO_LOW -> "当前 BMI 低于 18.5，不建议减脂"
        BlockReason.PACE_TOO_AGGRESSIVE_FOR_LOW_BMI -> "BMI 偏低，请选择温和节奏"
        BlockReason.TARGET_WEIGHT_NOT_LOWER -> "目标体重需要低于当前体重"
        BlockReason.TARGET_BMI_TOO_LOW -> "目标 BMI 不能低于 18.5"
        BlockReason.PREGNANT_OR_BREASTFEEDING -> "孕期/哺乳期不建议使用减脂目标"
        BlockReason.EATING_DISORDER_HISTORY -> "有进食障碍史时请先咨询专业人士"
        BlockReason.INVALID_MEAL_SPLIT -> "三餐比例不合法"
        BlockReason.FLOOR_ABOVE_TDEE -> "当前活动量下无法安全减脂，请先增加活动"
        BlockReason.NO_SAFE_DEFICIT -> "当前没有安全热量缺口，请先增加活动"
    }

    private fun parseArray(json: String): List<String> = runCatching {
        JSONArray(json).let { array ->
            List(array.length()) { index -> array.getString(index) }
        }
    }.getOrDefault(emptyList())

    private fun format(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)

    private fun String.filterDecimal(): String =
        filter { it.isDigit() || it == '.' }.let { value ->
            val firstDot = value.indexOf('.')
            if (firstDot < 0) value else value.take(firstDot + 1) + value.drop(firstDot + 1).replace(".", "")
        }

    private fun OnboardingUiState.toDraft(): OnboardingDraft = OnboardingDraft(
        step = step,
        sex = sex,
        birthYear = birthYear,
        heightCm = heightCm,
        currentWeightKg = currentWeightKg,
        waistCm = waistCm,
        hipCm = hipCm,
        chestCm = chestCm,
        bodyFatPct = bodyFatPct,
        targetWeightKg = targetWeightKg,
        pace = pace,
        activityLevel = activityLevel,
        allergies = allergies.toList(),
        dislikes = dislikes,
        diningMode = diningMode,
        maxPrepMin = maxPrepMin,
        cookingSkill = cookingSkill,
        isEditing = isEditing,
    )

    private fun OnboardingDraft.toState(): OnboardingUiState = OnboardingUiState(
        step = step,
        sex = sex,
        birthYear = birthYear,
        heightCm = heightCm,
        currentWeightKg = currentWeightKg,
        waistCm = waistCm,
        hipCm = hipCm,
        chestCm = chestCm,
        bodyFatPct = bodyFatPct,
        targetWeightKg = targetWeightKg,
        pace = pace,
        activityLevel = activityLevel,
        allergies = allergies.toSet(),
        dislikes = dislikes,
        diningMode = diningMode,
        maxPrepMin = maxPrepMin,
        cookingSkill = cookingSkill,
        isEditing = isEditing,
        isLoading = false,
    )

    companion object {
        private const val DRAFT_KEY = "onboarding_draft"
    }
}
