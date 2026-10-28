package io.github.origami019.meallens.domain.nutrition

import io.github.origami019.meallens.data.local.ActivityLevel
import io.github.origami019.meallens.data.local.Pace
import io.github.origami019.meallens.data.local.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FatLossCalculatorTest {

    @Test
    fun n01_standardMale() {
        val result = success(calculate())
        assertEquals(1673.75, result.bmr, 0.01)
        assertEquals(2594.31, result.tdee, 0.1)
        assertEquals(2090, result.targetKcal)
        assertEquals(0.46, result.rateKgPerWeek, 0.01)
        assertEquals(126, result.proteinG)
        assertEquals(58, result.fatG)
        assertEquals(266, result.carbG)
        assertEquals(29, result.fiberG)
        assertEquals(listOf(627, 836, 627), result.mealKcal)
        assertEquals(11, result.weeksToGoal)
    }

    @Test
    fun n02_femaleRaisedToFloor() {
        val result = success(
            calculate(
                sex = Sex.FEMALE,
                age = 30,
                heightCm = 165.0,
                currentKg = 65.0,
                targetKg = 58.0,
                activity = ActivityLevel.LIGHT,
            ),
        )
        assertEquals(1370.25, result.bmr, 0.01)
        assertEquals(1884.09, result.tdee, 0.1)
        assertEquals(1510, result.targetKcal)
        assertEquals(0.34, result.rateKgPerWeek, 0.01)
        assertEquals(117, result.proteinG)
        assertEquals(42, result.fatG)
        assertEquals(166, result.carbG)
        assertEquals(25, result.fiberG)
        assertEquals(listOf(453, 604, 453), result.mealKcal)
        assertEquals(21, result.weeksToGoal)
        assertTrue(NutritionWarning.TARGET_RAISED_TO_FLOOR in result.warnings)
    }

    @Test
    fun n03_bmi30_usesTargetWeightForProtein() {
        val result = success(
            calculate(
                age = 40,
                heightCm = 180.0,
                currentKg = 100.0,
                targetKg = 90.0,
                activity = ActivityLevel.SEDENTARY,
            ),
        )
        assertEquals(2130, result.targetKcal)
        assertEquals(0.17, result.rateKgPerWeek, 0.01)
        assertEquals(162, result.proteinG)
        assertEquals(59, result.fatG)
        assertEquals(238, result.carbG)
        assertEquals(30, result.fiberG)
        assertEquals(listOf(639, 852, 639), result.mealKcal)
    }

    @Test
    fun n04_katchBodyFat() {
        val result = success(
            calculate(
                age = 30,
                bodyFatPct = 20.0,
            ),
        )
        assertEquals(1579.6, result.bmr, 0.1)
        assertEquals(2448.38, result.tdee, 0.1)
        assertEquals(1950, result.targetKcal)
        assertEquals(126, result.proteinG)
        assertEquals(54, result.fatG)
        assertEquals(240, result.carbG)
        assertEquals(27, result.fiberG)
        assertEquals(listOf(585, 780, 585), result.mealKcal)
    }

    @Test
    fun n05_fastCappedBy25PercentTdee() {
        val result = success(calculate(pace = Pace.FAST))
        assertEquals(1950, result.targetKcal)
        assertEquals(0.59, result.rateKgPerWeek, 0.01)
    }

    @Test
    fun n06_blocksUnderweightBmi() {
        val result = calculate(
            sex = Sex.FEMALE,
            age = 22,
            heightCm = 160.0,
            currentKg = 45.0,
            targetKg = 42.0,
            activity = ActivityLevel.SEDENTARY,
        )
        assertBlocked(result, BlockReason.BMI_TOO_LOW)
    }

    @Test
    fun n07_blocksAge() {
        assertBlocked(calculate(age = 17), BlockReason.AGE_OUT_OF_RANGE)
    }

    @Test
    fun n08_blocksPregnancy() {
        assertBlocked(
            calculate(pregnantOrBreastfeeding = true),
            BlockReason.PREGNANT_OR_BREASTFEEDING,
        )
    }

    @Test
    fun n09_blocksWhenSafetyFloorCannotBeMet() {
        val result = calculate(
            sex = Sex.FEMALE,
            age = 70,
            heightCm = 150.0,
            currentKg = 40.0,
            targetKg = 38.0,
            activity = ActivityLevel.SEDENTARY,
        )
        assertTrue(result is NutritionResult.Blocked)
    }

    @Test
    fun n10_lowBmiRequiresGentle() {
        val common = profile(
            sex = Sex.FEMALE,
            age = 25,
            heightCm = 165.0,
            currentKg = 52.0,
            targetKg = 51.0,
            activity = ActivityLevel.SEDENTARY,
        )
        assertBlocked(
            calculate(common.copy(pace = Pace.STANDARD)),
            BlockReason.PACE_TOO_AGGRESSIVE_FOR_LOW_BMI,
        )
        val gentle = success(calculate(common.copy(pace = Pace.GENTLE)))
        assertEquals(1400, gentle.targetKcal)
        assertEquals(0.11, gentle.rateKgPerWeek, 0.01)
    }

    @Test
    fun n11_blocksTargetNotLower() {
        assertBlocked(
            calculate(currentKg = 70.0, targetKg = 72.0),
            BlockReason.TARGET_WEIGHT_NOT_LOWER,
        )
    }

    @Test
    fun n12_blocksTargetBmi() {
        assertBlocked(
            calculate(currentKg = 65.0, targetKg = 50.0),
            BlockReason.TARGET_BMI_TOO_LOW,
        )
    }

    @Test
    fun n13_mealSplitLastAdjustment() {
        val result = success(calculate(mealSplit = listOf(40, 40, 20)))
        assertEquals(listOf(836, 836, 418), result.mealKcal)
    }

    @Test
    fun n14_rejectsMealSplitOver45() {
        assertBlocked(
            calculate(mealSplit = listOf(50, 30, 20)),
            BlockReason.INVALID_MEAL_SPLIT,
        )
    }

    @Test
    fun n15_imperialConversion() {
        val result = success(
            calculate(
                heightCm = UnitConversions.inchesToCentimeters(69.0),
                currentKg = UnitConversions.poundsToKilograms(154.0),
            ),
        )
        assertEquals(2090.0, result.targetKcal.toDouble(), 10.0)
    }

    @Test
    fun n16_negativeAdjustment() {
        val result = success(calculate(adjustmentKcal = -100))
        assertEquals(1990, result.targetKcal)
        assertEquals(1841.13, result.bmr * 1.1, 0.01)
    }

    @Test
    fun n17_positiveAdjustmentDoesNotExceedTdee() {
        val result = success(
            calculate(
                sex = Sex.FEMALE,
                age = 30,
                heightCm = 165.0,
                currentKg = 65.0,
                targetKg = 58.0,
                activity = ActivityLevel.LIGHT,
                adjustmentKcal = 300,
            ),
        )
        assertEquals(1810, result.targetKcal)
        assertEquals(0.07, result.rateKgPerWeek, 0.01)
    }

    @Test
    fun n18_invalidBodyFatIgnored() {
        val result = success(calculate(bodyFatPct = 70.0))
        assertEquals(2090, result.targetKcal)
        assertTrue(NutritionWarning.BODY_FAT_IGNORED in result.warnings)
    }

    @Test
    fun n19_snackReducesRemainingButNotMealTargets() {
        val result = success(calculate())
        assertEquals(listOf(627, 836, 627), result.mealKcal)
        assertEquals(1890, result.remainingKcal(200))
    }

    @Test
    fun n20_formulaVersionIsStamped() {
        val result = success(calculate())
        assertEquals(FatLossCalculator.FORMULA_VERSION, result.formulaVersion)
    }

    private fun calculate(profile: NutritionProfile): NutritionResult =
        FatLossCalculator.calculate(profile)

    private fun calculate(
        sex: Sex = Sex.MALE,
        age: Int = 25,
        heightCm: Double = 175.0,
        currentKg: Double = 70.0,
        targetKg: Double = 65.0,
        bodyFatPct: Double? = null,
        activity: ActivityLevel = ActivityLevel.MODERATE,
        pace: Pace = Pace.STANDARD,
        adjustmentKcal: Int = 0,
        mealSplit: List<Int> = listOf(30, 40, 30),
        pregnantOrBreastfeeding: Boolean = false,
        eatingDisorderHistory: Boolean = false,
    ): NutritionResult = FatLossCalculator.calculate(
        profile(
            sex = sex,
            age = age,
            heightCm = heightCm,
            currentKg = currentKg,
            targetKg = targetKg,
            bodyFatPct = bodyFatPct,
            activity = activity,
            pace = pace,
            adjustmentKcal = adjustmentKcal,
            mealSplit = mealSplit,
            pregnantOrBreastfeeding = pregnantOrBreastfeeding,
            eatingDisorderHistory = eatingDisorderHistory,
        ),
    )

    private fun profile(
        sex: Sex = Sex.MALE,
        age: Int = 25,
        heightCm: Double = 175.0,
        currentKg: Double = 70.0,
        targetKg: Double = 65.0,
        bodyFatPct: Double? = null,
        activity: ActivityLevel = ActivityLevel.MODERATE,
        pace: Pace = Pace.STANDARD,
        adjustmentKcal: Int = 0,
        mealSplit: List<Int> = listOf(30, 40, 30),
        pregnantOrBreastfeeding: Boolean = false,
        eatingDisorderHistory: Boolean = false,
    ): NutritionProfile = NutritionProfile(
        sex = sex,
        age = age,
        heightCm = heightCm,
        currentWeightKg = currentKg,
        targetWeightKg = targetKg,
        bodyFatPct = bodyFatPct,
        activityLevel = activity,
        pace = pace,
        calorieAdjustmentKcal = adjustmentKcal,
        mealSplit = mealSplit,
        pregnantOrBreastfeeding = pregnantOrBreastfeeding,
        eatingDisorderHistory = eatingDisorderHistory,
    )

    private fun success(result: NutritionResult): NutritionResult.Success {
        assertTrue("Expected Success, got $result", result is NutritionResult.Success)
        return result as NutritionResult.Success
    }

    private fun assertBlocked(result: NutritionResult, reason: BlockReason) {
        assertTrue("Expected Blocked, got $result", result is NutritionResult.Blocked)
        assertEquals(reason, (result as NutritionResult.Blocked).reason)
    }
}
