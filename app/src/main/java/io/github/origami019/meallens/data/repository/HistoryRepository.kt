package io.github.origami019.meallens.data.repository

import io.github.origami019.meallens.data.local.MealEntryDao
import io.github.origami019.meallens.data.local.WeightLogDao
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class DayMark(
    val hasMeals: Boolean,
    val hasWeight: Boolean,
)

@Singleton
class HistoryRepository @Inject constructor(
    private val mealEntryDao: MealEntryDao,
    private val weightLogDao: WeightLogDao,
) {
    fun observeMarks(from: LocalDate, to: LocalDate): Flow<Map<LocalDate, DayMark>> =
        combine(
            mealEntryDao.observeDatesInRange(from.toString(), to.toString()),
            weightLogDao.observeRange(from.toString(), to.toString()),
        ) { mealDates, weights ->
            val meals = mealDates.mapNotNull { raw ->
                runCatching { LocalDate.parse(raw) }.getOrNull()
            }.toSet()
            val weightDates = weights.mapNotNull { raw ->
                runCatching { LocalDate.parse(raw.date) }.getOrNull()
            }.toSet()
            (meals + weightDates).associateWith { date ->
                DayMark(
                    hasMeals = date in meals,
                    hasWeight = date in weightDates,
                )
            }
        }
}
