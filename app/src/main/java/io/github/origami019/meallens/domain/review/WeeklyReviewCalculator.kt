package io.github.origami019.meallens.domain.review

import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

object WeeklyReviewCalculator {
    const val MIN_WEIGHT_DAYS = 4
    const val MIN_MEAL_DAYS = 3
    const val ADHERENCE_MIN = 0.70
    const val PLATEAU_DELTA_KG = -0.2

    fun calculate(input: WeeklyReviewInput): WeeklyReview {
        val today = input.today
        val lastStart = today.minusDays(6)
        val previousEnd = lastStart.minusDays(1)
        val previousStart = previousEnd.minusDays(6)

        val weightsByDate = input.weights
            .groupBy { it.date }
            .mapValues { (_, values) -> values.last().weightKg }
        val lastWeights = weightsByDate.filterKeys { it >= lastStart && it <= today }
        val previousWeights = weightsByDate.filterKeys { it >= previousStart && it <= previousEnd }

        val mealDays = input.mealDays
            .filter { it.date >= lastStart && it.date <= today }
            .groupBy { it.date }
            .mapValues { (_, values) -> values.first() }
        val daysWithMeals = mealDays.count { it.value.entryCount > 0 }

        val adherenceDays = mealDays.count { (date, day) ->
            val target = input.targets[date]
            target != null && target > 0 && abs(day.totalKcal - target) <= target * 0.10
        }
        val adherence = adherenceDays / 7.0

        val averageLast = lastWeights.values.averageOrNull()
        val averagePrevious = previousWeights.values.averageOrNull()
        val delta = if (averageLast != null && averagePrevious != null) {
            averageLast - averagePrevious
        } else {
            null
        }

        val base = WeeklyReview(
            status = WeeklyReviewStatus.INSUFFICIENT_DATA,
            startDate = lastStart,
            endDate = today,
            averageWeightKg = averageLast,
            previousAverageWeightKg = averagePrevious,
            deltaKg = delta,
            weightDaysLast = lastWeights.size,
            weightDaysPrevious = previousWeights.size,
            loggingDays = daysWithMeals,
            adherenceDays = adherenceDays,
            adherence = adherence,
            plateau = false,
            suggestedDeltaKcal = null,
            message = "",
        )

        if (lastWeights.size < MIN_WEIGHT_DAYS || previousWeights.size < MIN_WEIGHT_DAYS) {
            return base.copy(
                message = "本周体重 ${lastWeights.size}/$MIN_WEIGHT_DAYS 天，上周 ${previousWeights.size}/$MIN_WEIGHT_DAYS 天；再记录几天就能复盘。",
            )
        }

        if (daysWithMeals < MIN_MEAL_DAYS) {
            return base.copy(
                status = WeeklyReviewStatus.RECORD_MORE,
                message = "本周只有 $daysWithMeals 天有餐食记录；先把记录补到至少 $MIN_MEAL_DAYS 天，再看趋势。",
            )
        }

        if (adherence < ADHERENCE_MIN) {
            return base.copy(
                status = WeeklyReviewStatus.RECORD_MORE,
                message = "本周记录完整度 ${percent(adherence)}；先把记录补到 5 天/周，暂时不调整热量。",
            )
        }

        val weight = averageLast ?: return base
        val change = delta ?: return base

        if (change < -0.01 * weight) {
            return base.copy(
                status = WeeklyReviewStatus.TOO_FAST,
                suggestedDeltaKcal = 100,
                message = "本周均重 ${kg(weight)} kg，比上周 ${signedKg(change)} kg，下降超过体重 1%；建议每天加 100–150 kcal。",
            )
        }

        if (change > PLATEAU_DELTA_KG) {
            if (input.previousPlateau) {
                return base.copy(
                    status = WeeklyReviewStatus.PLATEAU,
                    plateau = true,
                    suggestedDeltaKcal = -100,
                    message = "连续两周变化不足 0.2 kg，记录完整度 ${percent(adherence)}；可每天减 100–150 kcal，或每天多走 1500 步，选一个即可。",
                )
            }
            return base.copy(
                status = WeeklyReviewStatus.PLATEAU_WATCH,
                plateau = true,
                message = "本周变化不足 0.2 kg，先观察一周；下周仍没有变化，再考虑调整。",
            )
        }

        return base.copy(
            status = WeeklyReviewStatus.ON_TRACK,
            message = "本周均重 ${kg(weight)} kg，比上周 ${signedKg(change)} kg，节奏正好。记录 $daysWithMeals 天，继续保持。",
        )
    }

    private fun Collection<Double>.averageOrNull(): Double? =
        if (isEmpty()) null else average()

    private fun kg(value: Double): String = String.format(Locale.CHINA, "%.1f", value)

    private fun signedKg(value: Double): String =
        String.format(Locale.CHINA, "%+.1f", value)

    private fun percent(value: Double): String =
        String.format(Locale.CHINA, "%.0f%%", value * 100)
}
