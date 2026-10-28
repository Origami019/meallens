package io.github.origami019.meallens.domain.nutrition

import io.github.origami019.meallens.data.local.ActivityLevel
import io.github.origami019.meallens.data.local.Pace
import io.github.origami019.meallens.data.local.Sex

data class NutritionProfile(
    val sex: Sex,
    val age: Int,
    val heightCm: Double,
    val currentWeightKg: Double,
    val targetWeightKg: Double,
    val bodyFatPct: Double? = null,
    val activityLevel: ActivityLevel = ActivityLevel.LIGHT,
    val pace: Pace = Pace.STANDARD,
    val calorieAdjustmentKcal: Int = 0,
    val mealSplit: List<Int> = listOf(30, 40, 30),
    val pregnantOrBreastfeeding: Boolean = false,
    val eatingDisorderHistory: Boolean = false,
)

enum class BlockReason {
    AGE_OUT_OF_RANGE,
    HEIGHT_OUT_OF_RANGE,
    WEIGHT_OUT_OF_RANGE,
    TARGET_WEIGHT_OUT_OF_RANGE,
    BMI_TOO_LOW,
    PACE_TOO_AGGRESSIVE_FOR_LOW_BMI,
    TARGET_WEIGHT_NOT_LOWER,
    TARGET_BMI_TOO_LOW,
    PREGNANT_OR_BREASTFEEDING,
    EATING_DISORDER_HISTORY,
    INVALID_MEAL_SPLIT,
    FLOOR_ABOVE_TDEE,
    NO_SAFE_DEFICIT,
}

enum class NutritionWarning {
    BODY_FAT_IGNORED,
    TARGET_RAISED_TO_FLOOR,
    TARGET_RAISED_FOR_MACROS,
    NEAR_GOAL,
    ADJUSTMENT_CLAMPED,
}

sealed interface NutritionResult {
    data class Success(
        val bmr: Double,
        val tdee: Double,
        val targetKcal: Int,
        val effectiveDeficitKcal: Double,
        val proteinG: Int,
        val fatG: Int,
        val carbG: Int,
        val fiberG: Int,
        val mealKcal: List<Int>,
        val rateKgPerWeek: Double,
        val weeksToGoal: Int,
        val warnings: Set<NutritionWarning>,
        val formulaVersion: String,
    ) : NutritionResult {
        fun remainingKcal(consumedKcal: Int): Int =
            (targetKcal - consumedKcal).coerceAtLeast(0)
    }

    data class Blocked(
        val reason: BlockReason,
    ) : NutritionResult
}
