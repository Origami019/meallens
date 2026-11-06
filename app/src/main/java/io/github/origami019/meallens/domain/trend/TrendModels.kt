package io.github.origami019.meallens.domain.trend

import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.local.WeightLogEntity
import java.time.LocalDate
import kotlin.math.roundToInt

enum class TrendWindow(val days: Int, val label: String) {
    WEEK(7, "7 天"),
    MONTH(30, "30 天"),
    QUARTER(90, "90 天"),
}

data class TrendDay(
    val date: LocalDate,
    val weightKg: Double?,
    val kcal: Int,
    val proteinG: Double,
    val hasMeals: Boolean,
)

data class TrendData(
    val window: TrendWindow,
    val days: List<TrendDay>,
    val targetKcal: Int?,
    val targetProteinG: Double?,
    val weightChangeKg: Double?,
    val averageKcal: Int?,
    val recordedDays: Int,
    val proteinHitDays: Int,
    val hasAnyWeight: Boolean,
    val hasAnyMeals: Boolean,
)

fun buildTrendData(
    window: TrendWindow,
    today: LocalDate,
    weights: List<WeightLogEntity>,
    entries: List<MealEntryEntity>,
    target: DailyTargetEntity?,
): TrendData {
    val start = today.minusDays((window.days - 1).toLong())
    val weightByDate = weights
        .filter { it.date in start.toString()..today.toString() }
        .groupBy { it.date }
        .mapValues { (_, values) -> values.maxByOrNull { it.createdAt }?.weightKg }
    val entriesByDate = entries
        .filter { it.localDate in start.toString()..today.toString() }
        .groupBy { it.localDate }

    val days = (0 until window.days).map { offset ->
        val date = start.plusDays(offset.toLong())
        val dayEntries = entriesByDate[date.toString()].orEmpty()
        TrendDay(
            date = date,
            weightKg = weightByDate[date.toString()],
            kcal = dayEntries.sumOf { it.kcal },
            proteinG = dayEntries.sumOf { it.proteinG },
            hasMeals = dayEntries.isNotEmpty(),
        )
    }
    val weightDays = days.mapNotNull { it.weightKg }
    val mealDays = days.filter { it.hasMeals }
    val targetProtein = target?.proteinG?.toDouble()
    return TrendData(
        window = window,
        days = days,
        targetKcal = target?.kcalTarget,
        targetProteinG = targetProtein,
        weightChangeKg = if (weightDays.size >= 2) {
            weightDays.last() - weightDays.first()
        } else {
            null
        },
        averageKcal = mealDays.takeIf { it.isNotEmpty() }
            ?.map { it.kcal }
            ?.average()
            ?.roundToInt(),
        recordedDays = mealDays.size,
        proteinHitDays = if (targetProtein == null) {
            0
        } else {
            mealDays.count { it.proteinG >= targetProtein }
        },
        hasAnyWeight = weightDays.isNotEmpty(),
        hasAnyMeals = mealDays.isNotEmpty(),
    )
}
