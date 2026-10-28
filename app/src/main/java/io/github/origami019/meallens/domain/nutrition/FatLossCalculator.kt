package io.github.origami019.meallens.domain.nutrition

import io.github.origami019.meallens.data.local.ActivityLevel
import io.github.origami019.meallens.data.local.Pace
import io.github.origami019.meallens.data.local.Sex
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object FatLossCalculator {
    const val FORMULA_VERSION = "1.0.0"

    fun calculate(profile: NutritionProfile): NutritionResult {
        if (profile.age !in 18..75) return blocked(BlockReason.AGE_OUT_OF_RANGE)
        if (profile.heightCm !in 120.0..230.0) return blocked(BlockReason.HEIGHT_OUT_OF_RANGE)
        if (profile.currentWeightKg !in 30.0..250.0) return blocked(BlockReason.WEIGHT_OUT_OF_RANGE)
        if (profile.targetWeightKg !in 30.0..250.0) {
            return blocked(BlockReason.TARGET_WEIGHT_OUT_OF_RANGE)
        }
        if (profile.pregnantOrBreastfeeding) {
            return blocked(BlockReason.PREGNANT_OR_BREASTFEEDING)
        }
        if (profile.eatingDisorderHistory) {
            return blocked(BlockReason.EATING_DISORDER_HISTORY)
        }

        val heightM = profile.heightCm / 100.0
        val bmi = profile.currentWeightKg / (heightM * heightM)
        if (bmi < 18.5) return blocked(BlockReason.BMI_TOO_LOW)

        if (profile.targetWeightKg >= profile.currentWeightKg) {
            return blocked(BlockReason.TARGET_WEIGHT_NOT_LOWER)
        }
        val targetBmi = profile.targetWeightKg / (heightM * heightM)
        if (targetBmi < 18.5) return blocked(BlockReason.TARGET_BMI_TOO_LOW)

        if (bmi < 20.0 && profile.pace != Pace.GENTLE) {
            return blocked(BlockReason.PACE_TOO_AGGRESSIVE_FOR_LOW_BMI)
        }

        if (!isValidMealSplit(profile.mealSplit)) {
            return blocked(BlockReason.INVALID_MEAL_SPLIT)
        }

        val warnings = mutableSetOf<NutritionWarning>()
        val validBodyFat = profile.bodyFatPct?.takeIf { it in 3.0..60.0 }
        if (profile.bodyFatPct != null && validBodyFat == null) {
            warnings += NutritionWarning.BODY_FAT_IGNORED
        }

        val bmr = if (validBodyFat != null) {
            val leanMass = profile.currentWeightKg * (1.0 - validBodyFat / 100.0)
            370.0 + 21.6 * leanMass
        } else {
            when (profile.sex) {
                Sex.MALE -> 10.0 * profile.currentWeightKg +
                    6.25 * profile.heightCm -
                    5.0 * profile.age +
                    5.0

                Sex.FEMALE -> 10.0 * profile.currentWeightKg +
                    6.25 * profile.heightCm -
                    5.0 * profile.age -
                    161.0
            }
        }
        val tdee = bmr * activityFactor(profile.activityLevel)
        val floorKcal = max(
            bmr * 1.1,
            if (profile.sex == Sex.FEMALE) 1200.0 else 1500.0,
        )

        if (floorKcal >= tdee) return blocked(BlockReason.FLOOR_ABOVE_TDEE)

        val paceDeficit = paceDeficit(profile.pace)
        val deficit = min(
            paceDeficit,
            min(0.25 * tdee, 0.01 * profile.currentWeightKg * 7700.0 / 7.0),
        )
        val adjustment = profile.calorieAdjustmentKcal.coerceIn(-300, 300)
        if (adjustment != profile.calorieAdjustmentKcal) {
            warnings += NutritionWarning.ADJUSTMENT_CLAMPED
        }

        var target = max(tdee - deficit, floorKcal)
        var raisedToFloor = tdee - deficit < floorKcal
        target += adjustment
        if (target < floorKcal) {
            target = floorKcal
            raisedToFloor = true
        }
        if (target >= tdee) return blocked(BlockReason.NO_SAFE_DEFICIT)
        target = min(target, tdee)

        var targetKcal = roundTo10(target)
        if (targetKcal > tdee) targetKcal = floorTo10(tdee)
        if (targetKcal < floorKcal) {
            targetKcal = ceilTo10(floorKcal)
            raisedToFloor = true
        }
        if (targetKcal >= tdee) return blocked(BlockReason.NO_SAFE_DEFICIT)
        if (raisedToFloor) warnings += NutritionWarning.TARGET_RAISED_TO_FLOOR
        if (profile.currentWeightKg - profile.targetWeightKg < 1.0) {
            warnings += NutritionWarning.NEAR_GOAL
        }

        val proteinBasis = if (bmi >= 30.0) profile.targetWeightKg else profile.currentWeightKg
        var proteinG = (1.8 * proteinBasis).roundToInt()
        var fatG = max(
            (targetKcal * 0.25 / 9.0).roundToInt(),
            (0.6 * proteinBasis).roundToInt(),
        )
        var carbG = ((targetKcal - 4 * proteinG - 9 * fatG) / 4.0).roundToInt()

        if (carbG < 50) {
            fatG = (0.6 * proteinBasis).roundToInt()
            carbG = ((targetKcal - 4 * proteinG - 9 * fatG) / 4.0).roundToInt()
        }
        if (carbG < 50) {
            proteinG = (1.6 * proteinBasis).roundToInt()
            carbG = ((targetKcal - 4 * proteinG - 9 * fatG) / 4.0).roundToInt()
        }
        if (carbG < 50) {
            targetKcal = ceilTo10(4.0 * proteinG + 9.0 * fatG + 200.0)
            if (targetKcal >= tdee) return blocked(BlockReason.NO_SAFE_DEFICIT)
            warnings += NutritionWarning.TARGET_RAISED_FOR_MACROS
            carbG = ((targetKcal - 4 * proteinG - 9 * fatG) / 4.0).roundToInt()
        }

        val effectiveDeficit = tdee - targetKcal
        if (effectiveDeficit <= 0) return blocked(BlockReason.NO_SAFE_DEFICIT)
        val rateKgPerWeek = effectiveDeficit * 7.0 / 7700.0
        if (rateKgPerWeek <= 0.0) return blocked(BlockReason.NO_SAFE_DEFICIT)
        val weeksToGoal = ceil(
            (profile.currentWeightKg - profile.targetWeightKg) / rateKgPerWeek,
        ).toInt()

        val fiberG = (14.0 * targetKcal / 1000.0).roundToInt().coerceIn(25, 35)
        val mealKcal = calculateMealKcal(targetKcal, profile.mealSplit)

        return NutritionResult.Success(
            bmr = bmr,
            tdee = tdee,
            targetKcal = targetKcal,
            effectiveDeficitKcal = effectiveDeficit,
            proteinG = proteinG,
            fatG = fatG,
            carbG = carbG,
            fiberG = fiberG,
            mealKcal = mealKcal,
            rateKgPerWeek = rateKgPerWeek,
            weeksToGoal = weeksToGoal,
            warnings = warnings,
            formulaVersion = FORMULA_VERSION,
        )
    }

    private fun isValidMealSplit(split: List<Int>): Boolean =
        split.size == 3 &&
            split.sum() == 100 &&
            split.all { it in 20..45 }

    private fun calculateMealKcal(targetKcal: Int, split: List<Int>): List<Int> {
        val meals = split.map { (targetKcal * it / 100.0).roundToInt() }.toMutableList()
        meals[meals.lastIndex] += targetKcal - meals.sum()
        return meals
    }

    private fun activityFactor(level: ActivityLevel): Double = when (level) {
        ActivityLevel.SEDENTARY -> 1.2
        ActivityLevel.LIGHT -> 1.375
        ActivityLevel.MODERATE -> 1.55
        ActivityLevel.ACTIVE -> 1.725
        ActivityLevel.VERY_ACTIVE -> 1.9
    }

    private fun paceDeficit(pace: Pace): Double = when (pace) {
        Pace.GENTLE -> 300.0
        Pace.STANDARD -> 500.0
        Pace.FAST -> 700.0
    }

    private fun roundTo10(value: Double): Int = ((value + 5.0) / 10.0).toInt() * 10

    private fun ceilTo10(value: Double): Int = ceil(value / 10.0).toInt() * 10

    private fun floorTo10(value: Double): Int = floor(value / 10.0).toInt() * 10

    private fun blocked(reason: BlockReason): NutritionResult.Blocked =
        NutritionResult.Blocked(reason)
}
