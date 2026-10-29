package io.github.origami019.meallens.data.repository

import io.github.origami019.meallens.data.local.DailyTargetDao
import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.UserProfileDao
import io.github.origami019.meallens.data.local.UserProfileEntity
import io.github.origami019.meallens.domain.nutrition.FatLossCalculator
import io.github.origami019.meallens.domain.nutrition.NutritionProfile
import io.github.origami019.meallens.domain.nutrition.NutritionResult
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

@Singleton
class ProfileRepository @Inject constructor(
    private val userProfileDao: UserProfileDao,
    private val dailyTargetDao: DailyTargetDao,
) {
    fun observeProfile(): Flow<UserProfileEntity?> = userProfileDao.observe()

    fun observeTarget(date: String): Flow<DailyTargetEntity?> = dailyTargetDao.observe(date)

    suspend fun ensureTodayTarget(date: String = LocalDate.now().toString()): Boolean {
        val profile = userProfileDao.get() ?: return false
        if (dailyTargetDao.get(date) != null) return true
        return calculateAndSave(profile, date) != null
    }

    private suspend fun calculateAndSave(
        profile: UserProfileEntity,
        date: String,
    ): DailyTargetEntity? {
        val age = LocalDate.now().year - profile.birthYear
        val result = FatLossCalculator.calculate(
            NutritionProfile(
                sex = profile.sex,
                age = age,
                heightCm = profile.heightCm,
                currentWeightKg = profile.currentWeightKg,
                targetWeightKg = profile.targetWeightKg,
                bodyFatPct = profile.bodyFatPct,
                activityLevel = profile.activityLevel,
                pace = profile.pace,
                calorieAdjustmentKcal = profile.calorieAdjustmentKcal,
                mealSplit = parseMealSplit(profile.mealSplitJson),
            ),
        )
        if (result !is NutritionResult.Success) return null

        val target = DailyTargetEntity(
            date = date,
            bmr = result.bmr,
            tdee = result.tdee,
            deficitKcal = result.effectiveDeficitKcal,
            kcalTarget = result.targetKcal,
            proteinG = result.proteinG,
            fatG = result.fatG,
            carbG = result.carbG,
            fiberG = result.fiberG,
            splitJson = profile.mealSplitJson,
            rateKgWeek = result.rateKgPerWeek,
            formulaVersion = result.formulaVersion,
            source = "FORMULA",
            createdAt = System.currentTimeMillis(),
        )
        dailyTargetDao.upsert(target)
        return target
    }

    private fun parseMealSplit(json: String): List<Int> =
        runCatching {
            JSONArray(json).let { array ->
                List(array.length()) { index -> array.getInt(index) }
            }
        }.getOrElse { listOf(30, 40, 30) }
}
