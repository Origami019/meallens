package io.github.origami019.meallens.domain.review

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyReviewCalculatorTest {
    private val today = LocalDate.of(2026, 11, 8)

    @Test
    fun insufficientWeightDataDoesNotSuggestAdjustment() {
        val review = calculate(
            lastWeight = 70.0,
            previousWeight = 70.0,
            lastDays = 3,
        )

        assertEquals(WeeklyReviewStatus.INSUFFICIENT_DATA, review.status)
        assertNull(review.suggestedDeltaKcal)
        assertEquals(3, review.weightDaysLast)
    }

    @Test
    fun lowAdherenceAsksToRecordMore() {
        val review = calculate(
            lastWeight = 70.0,
            previousWeight = 70.0,
            adherenceOverrides = (0..6).associateWith { 2200 },
        )

        assertEquals(WeeklyReviewStatus.RECORD_MORE, review.status)
        assertNull(review.suggestedDeltaKcal)
    }

    @Test
    fun fastLossSuggestsMoreCalories() {
        val review = calculate(lastWeight = 69.0, previousWeight = 70.5)

        assertEquals(WeeklyReviewStatus.TOO_FAST, review.status)
        assertEquals(100, review.suggestedDeltaKcal)
    }

    @Test
    fun firstFlatWeekIsWatchOnly() {
        val review = calculate(
            lastWeight = 70.4,
            previousWeight = 70.5,
            previousPlateau = false,
        )

        assertEquals(WeeklyReviewStatus.PLATEAU_WATCH, review.status)
        assertTrue(review.plateau)
        assertNull(review.suggestedDeltaKcal)
    }

    @Test
    fun secondFlatWeekSuggestsLessCalories() {
        val review = calculate(
            lastWeight = 70.4,
            previousWeight = 70.5,
            previousPlateau = true,
        )

        assertEquals(WeeklyReviewStatus.PLATEAU, review.status)
        assertEquals(-100, review.suggestedDeltaKcal)
    }

    @Test
    fun normalLossIsOnTrack() {
        val review = calculate(lastWeight = 69.7, previousWeight = 70.0)

        assertEquals(WeeklyReviewStatus.ON_TRACK, review.status)
        assertNull(review.suggestedDeltaKcal)
    }

    private fun calculate(
        lastWeight: Double,
        previousWeight: Double,
        lastDays: Int = 7,
        previousDays: Int = 7,
        adherenceOverrides: Map<Int, Int> = emptyMap(),
        previousPlateau: Boolean = false,
    ): WeeklyReview {
        val lastDates = (0..6).map { today.minusDays(it.toLong()) }
        val previousDates = (7..13).map { today.minusDays(it.toLong()) }
        val lastWeights = lastDates.take(lastDays).map { ReviewWeight(it, lastWeight) }
        val previousWeights = previousDates.take(previousDays).map { ReviewWeight(it, previousWeight) }
        val mealDates = lastDates
        val mealDays = mealDates.map { date ->
            val index = lastDates.indexOf(date)
            val kcal = adherenceOverrides[index] ?: 1800
            ReviewMealDay(date, entryCount = 3, totalKcal = kcal)
        }
        val targets = (lastDates + previousDates).associateWith { 1800 }

        return WeeklyReviewCalculator.calculate(
            WeeklyReviewInput(
                today = today,
                weights = lastWeights + previousWeights,
                mealDays = mealDays,
                targets = targets,
                previousPlateau = previousPlateau,
            ),
        )
    }
}
