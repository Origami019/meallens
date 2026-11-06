package io.github.origami019.meallens.domain.trend

import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.EntrySource
import io.github.origami019.meallens.data.local.EntryStatus
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.local.WeightLogEntity
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrendModelsTest {
    private val today = LocalDate.of(2026, 11, 7)
    private val target = DailyTargetEntity(
        date = today.toString(),
        bmr = 1500.0,
        tdee = 2050.0,
        deficitKcal = 280.0,
        kcalTarget = 1770,
        proteinG = 144,
        fatG = 49,
        carbG = 188,
        fiberG = 25,
        splitJson = "[30,40,30]",
        rateKgWeek = 0.37,
        formulaVersion = "1.0.0",
        source = "FORMULA",
        createdAt = 0,
    )

    @Test
    fun aggregatesWeightMealsAndProteinHitDays() {
        val result = buildTrendData(
            window = TrendWindow.WEEK,
            today = today,
            weights = listOf(
                weight("2026-11-01", 70.0, 1),
                weight("2026-11-07", 69.2, 2),
            ),
            entries = listOf(
                meal("2026-11-06", 1600, 150.0),
                meal("2026-11-07", 800, 40.0),
            ),
            target = target,
        )

        assertEquals(7, result.days.size)
        assertEquals(LocalDate.of(2026, 11, 1), result.days.first().date)
        assertEquals(69.2, result.days.last().weightKg!!, 0.0)
        assertEquals(-0.8, result.weightChangeKg!!, 0.0001)
        assertEquals(1200, result.averageKcal)
        assertEquals(2, result.recordedDays)
        assertEquals(1, result.proteinHitDays)
        assertEquals(1770, result.targetKcal)
        assertTrue(result.hasAnyWeight)
        assertTrue(result.hasAnyMeals)
    }

    @Test
    fun emptyDataReturnsEmptyState() {
        val result = buildTrendData(
            window = TrendWindow.MONTH,
            today = today,
            weights = emptyList(),
            entries = emptyList(),
            target = null,
        )

        assertEquals(30, result.days.size)
        assertNull(result.weightChangeKg)
        assertNull(result.averageKcal)
        assertEquals(0, result.recordedDays)
        assertEquals(0, result.proteinHitDays)
        assertFalse(result.hasAnyWeight)
        assertFalse(result.hasAnyMeals)
    }

    @Test
    fun duplicateWeightOnSameDateUsesLatestRecord() {
        val result = buildTrendData(
            window = TrendWindow.WEEK,
            today = today,
            weights = listOf(
                weight("2026-11-07", 70.0, 1),
                weight("2026-11-07", 69.0, 5),
            ),
            entries = emptyList(),
            target = target,
        )

        assertEquals(69.0, result.days.last().weightKg!!, 0.0)
        assertNull(result.weightChangeKg)
    }

    private fun weight(date: String, kg: Double, createdAt: Long) = WeightLogEntity(
        date = date,
        weightKg = kg,
        createdAt = createdAt,
    )

    private fun meal(date: String, kcal: Int, protein: Double) = MealEntryEntity(
        id = "$date-$kcal",
        eatenAt = 0,
        localDate = date,
        mealType = MealType.LUNCH,
        source = EntrySource.MANUAL,
        status = EntryStatus.CONFIRMED,
        title = "测试",
        kcal = kcal,
        kcalLow = kcal,
        kcalHigh = kcal,
        proteinG = protein,
        fatG = 10.0,
        carbG = 20.0,
        createdAt = 0,
        updatedAt = 0,
    )
}
