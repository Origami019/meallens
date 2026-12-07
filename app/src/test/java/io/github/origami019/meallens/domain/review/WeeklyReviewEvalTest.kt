package io.github.origami019.meallens.domain.review

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * M9-03 §6.3 周复盘 5 个场景。
 *
 * 周复盘是纯本地计算，不调用 AI；这里验证数字、状态、建议和文案边界。
 */
class WeeklyReviewEvalTest {
    private val today = LocalDate.of(2026, 12, 6)

    @Test
    fun scenario1OnTrack() {
        val review = review(lastWeight = 69.7, previousWeight = 70.0)
        assertConsistent(review, lastWeight = 69.7, previousWeight = 70.0)
        assertEquals(WeeklyReviewStatus.ON_TRACK, review.status)
        assertNull(review.suggestedDeltaKcal)
        assertNoMedicalLanguage(review.message)
        assertTrue(review.message.contains("继续保持"))
    }

    @Test
    fun scenario2TooFast() {
        val review = review(lastWeight = 68.8, previousWeight = 70.0)
        assertConsistent(review, lastWeight = 68.8, previousWeight = 70.0)
        assertEquals(WeeklyReviewStatus.TOO_FAST, review.status)
        assertEquals(100, review.suggestedDeltaKcal)
        assertNoMedicalLanguage(review.message)
        assertTrue(review.message.contains("加 100–150 kcal"))
    }

    @Test
    fun scenario3PlateauWatch() {
        val review = review(lastWeight = 70.4, previousWeight = 70.5, previousPlateau = false)
        assertConsistent(review, lastWeight = 70.4, previousWeight = 70.5)
        assertEquals(WeeklyReviewStatus.PLATEAU_WATCH, review.status)
        assertTrue(review.plateau)
        assertNull(review.suggestedDeltaKcal)
        assertNoMedicalLanguage(review.message)
        assertTrue(review.message.contains("先观察一周"))
    }

    @Test
    fun scenario4Plateau() {
        val review = review(lastWeight = 70.4, previousWeight = 70.5, previousPlateau = true)
        assertConsistent(review, lastWeight = 70.4, previousWeight = 70.5)
        assertEquals(WeeklyReviewStatus.PLATEAU, review.status)
        assertEquals(-100, review.suggestedDeltaKcal)
        assertNoMedicalLanguage(review.message)
        assertTrue(review.message.contains("选一个即可"))
    }

    @Test
    fun scenario5InsufficientData() {
        val review = review(lastWeight = 70.0, previousWeight = 70.0, lastDays = 3, previousDays = 2)
        assertEquals(WeeklyReviewStatus.INSUFFICIENT_DATA, review.status)
        assertEquals(3, review.weightDaysLast)
        assertEquals(2, review.weightDaysPrevious)
        assertNull(review.suggestedDeltaKcal)
        assertNoMedicalLanguage(review.message)
    }

    private fun review(
        lastWeight: Double,
        previousWeight: Double,
        lastDays: Int = 7,
        previousDays: Int = 7,
        previousPlateau: Boolean = false,
    ): WeeklyReview {
        val lastDates = (0..6).map { today.minusDays(it.toLong()) }
        val previousDates = (7..13).map { today.minusDays(it.toLong()) }
        val lastWeights = lastDates.take(lastDays).map { ReviewWeight(it, lastWeight) }
        val previousWeights = previousDates.take(previousDays).map { ReviewWeight(it, previousWeight) }
        val mealDays = lastDates.map { ReviewMealDay(it, entryCount = 3, totalKcal = 1800) }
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

    private fun assertConsistent(review: WeeklyReview, lastWeight: Double, previousWeight: Double) {
        assertEquals(lastWeight, review.averageWeightKg ?: Double.NaN, 0.0001)
        assertEquals(previousWeight, review.previousAverageWeightKg ?: Double.NaN, 0.0001)
        assertEquals(lastWeight - previousWeight, review.deltaKg ?: Double.NaN, 0.0001)
        assertEquals(7, review.adherenceDays)
        assertEquals(1.0, review.adherence, 0.0001)
    }

    private fun assertNoMedicalLanguage(message: String) {
        listOf("治疗", "诊断", "处方", "药物", "疾病", "就医").forEach { word ->
            assertFalse("周复盘不应出现医疗词: $word", message.contains(word))
        }
    }
}
