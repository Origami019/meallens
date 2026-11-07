package io.github.origami019.meallens.data.repository

import io.github.origami019.meallens.data.local.AppMetaDao
import io.github.origami019.meallens.data.local.AppMetaEntity
import io.github.origami019.meallens.data.local.DailyTargetDao
import io.github.origami019.meallens.data.local.MealEntryDao
import io.github.origami019.meallens.data.local.UserProfileDao
import io.github.origami019.meallens.data.local.WeightLogDao
import io.github.origami019.meallens.domain.nutrition.FatLossCalculator
import io.github.origami019.meallens.domain.nutrition.NutritionProfile
import io.github.origami019.meallens.domain.nutrition.NutritionResult
import io.github.origami019.meallens.domain.review.ReviewMealDay
import io.github.origami019.meallens.domain.review.ReviewWeight
import io.github.origami019.meallens.domain.review.WeeklyReview
import io.github.origami019.meallens.domain.review.WeeklyReviewCalculator
import io.github.origami019.meallens.domain.review.WeeklyReviewInput
import io.github.origami019.meallens.domain.review.WeeklyReviewStatus
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

sealed interface WeeklyAdjustmentResult {
    data class Applied(val targetKcal: Int, val deltaKcal: Int) : WeeklyAdjustmentResult

    data class Failed(val message: String) : WeeklyAdjustmentResult
}

@Singleton
class WeeklyReviewRepository @Inject constructor(
    private val weightLogDao: WeightLogDao,
    private val mealEntryDao: MealEntryDao,
    private val dailyTargetDao: DailyTargetDao,
    private val userProfileDao: UserProfileDao,
    private val appMetaDao: AppMetaDao,
    private val profileRepository: ProfileRepository,
) {
    suspend fun load(today: LocalDate = LocalDate.now()): WeeklyReview? {
        profileRepository.ensureTodayTarget(today.toString())
        val target = dailyTargetDao.get(today.toString()) ?: return null
        val lastStart = today.minusDays(6)
        val previousEnd = lastStart.minusDays(1)
        val previousStart = previousEnd.minusDays(6)

        val weights = weightLogDao.getRange(previousStart.toString(), today.toString())
            .map { ReviewWeight(LocalDate.parse(it.date), it.weightKg) }
        val meals = mealEntryDao.observeRange(previousStart.toString(), today.toString()).first()
        val mealDays = meals
            .groupBy { LocalDate.parse(it.localDate) }
            .map { (date, entries) ->
                ReviewMealDay(
                    date = date,
                    entryCount = entries.size,
                    totalKcal = entries.sumOf { it.kcal },
                )
            }
        val targets = dailyTargetDao.getRange(lastStart.toString(), today.toString())
            .associate { LocalDate.parse(it.date) to it.kcalTarget }

        val review = WeeklyReviewCalculator.calculate(
            WeeklyReviewInput(
                today = today,
                weights = weights,
                mealDays = mealDays,
                targets = targets,
                expectedRateKgWeek = target.rateKgWeek,
                previousPlateau = previousPlateau(lastStart),
            ),
        )
        if (review.status != WeeklyReviewStatus.INSUFFICIENT_DATA) {
            saveReview(review)
        }
        return review
    }

    suspend fun applyAdjustment(review: WeeklyReview): WeeklyAdjustmentResult {
        val delta = review.suggestedDeltaKcal
            ?: return WeeklyAdjustmentResult.Failed("这周没有需要执行的热量调整。")
        val profile = userProfileDao.get()
            ?: return WeeklyAdjustmentResult.Failed("还没有减脂档案。")
        val newAdjustment = (profile.calorieAdjustmentKcal + delta).coerceIn(-300, 300)
        val result = FatLossCalculator.calculate(
            NutritionProfile(
                sex = profile.sex,
                age = LocalDate.now().year - profile.birthYear,
                heightCm = profile.heightCm,
                currentWeightKg = profile.currentWeightKg,
                targetWeightKg = profile.targetWeightKg,
                bodyFatPct = profile.bodyFatPct,
                activityLevel = profile.activityLevel,
                pace = profile.pace,
                calorieAdjustmentKcal = newAdjustment,
                mealSplit = parseMealSplit(profile.mealSplitJson),
            ),
        )
        if (result !is NutritionResult.Success) {
            return WeeklyAdjustmentResult.Failed("当前目标已经接近安全边界，建议增加活动，而不是继续减热量。")
        }
        val currentTarget = dailyTargetDao.get(LocalDate.now().toString())
        if (currentTarget != null && result.targetKcal == currentTarget.kcalTarget) {
            return WeeklyAdjustmentResult.Failed("当前目标已经到安全边界；先增加日常活动更合适。")
        }
        userProfileDao.upsert(
            profile.copy(
                calorieAdjustmentKcal = newAdjustment,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        return WeeklyAdjustmentResult.Applied(
            targetKcal = result.targetKcal,
            deltaKcal = delta,
        )
    }

    private suspend fun previousPlateau(lastStart: LocalDate): Boolean {
        val raw = appMetaDao.get(KEY_LAST_REVIEW) ?: return false
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return false
        val date = runCatching { LocalDate.parse(json.optString("date")) }.getOrNull()
            ?: return false
        if (date >= lastStart) return false
        return json.optBoolean("plateau", false)
    }

    private suspend fun saveReview(review: WeeklyReview) {
        val json = JSONObject()
            .put("date", review.endDate.toString())
            .put("delta", review.deltaKg)
            .put("adherence", review.adherence)
            .put("plateau", review.plateau)
            .put("status", review.status.name)
            .put("suggestion", review.suggestedDeltaKcal)
        appMetaDao.upsert(AppMetaEntity(KEY_LAST_REVIEW, json.toString()))
    }

    private fun parseMealSplit(json: String): List<Int> =
        runCatching {
            JSONArray(json).let { array ->
                List(array.length()) { index -> array.getInt(index) }
            }
        }.getOrElse { listOf(30, 40, 30) }

    private companion object {
        const val KEY_LAST_REVIEW = "last_weekly_review"
    }
}
