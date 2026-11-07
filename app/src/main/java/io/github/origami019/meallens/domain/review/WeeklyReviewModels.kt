package io.github.origami019.meallens.domain.review

import java.time.LocalDate

enum class WeeklyReviewStatus {
    INSUFFICIENT_DATA,
    RECORD_MORE,
    TOO_FAST,
    PLATEAU_WATCH,
    PLATEAU,
    ON_TRACK,
}

data class WeeklyReview(
    val status: WeeklyReviewStatus,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val averageWeightKg: Double?,
    val previousAverageWeightKg: Double?,
    val deltaKg: Double?,
    val weightDaysLast: Int,
    val weightDaysPrevious: Int,
    val loggingDays: Int,
    val adherenceDays: Int,
    val adherence: Double,
    val plateau: Boolean,
    val suggestedDeltaKcal: Int?,
    val message: String,
)

data class ReviewWeight(
    val date: LocalDate,
    val weightKg: Double,
)

data class ReviewMealDay(
    val date: LocalDate,
    val entryCount: Int,
    val totalKcal: Int,
)

data class WeeklyReviewInput(
    val today: LocalDate,
    val weights: List<ReviewWeight>,
    val mealDays: List<ReviewMealDay>,
    val targets: Map<LocalDate, Int>,
    val expectedRateKgWeek: Double = 0.0,
    val previousPlateau: Boolean = false,
)
