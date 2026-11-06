package io.github.origami019.meallens.data.repository

import io.github.origami019.meallens.data.local.DailyTargetDao
import io.github.origami019.meallens.data.local.MealEntryDao
import io.github.origami019.meallens.data.local.WeightLogDao
import io.github.origami019.meallens.domain.trend.TrendData
import io.github.origami019.meallens.domain.trend.TrendWindow
import io.github.origami019.meallens.domain.trend.buildTrendData
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

@Singleton
class TrendRepository @Inject constructor(
    private val weightLogDao: WeightLogDao,
    private val mealEntryDao: MealEntryDao,
    private val dailyTargetDao: DailyTargetDao,
) {
    fun observe(window: TrendWindow, today: LocalDate): Flow<TrendData> {
        val from = today.minusDays((window.days - 1).toLong()).toString()
        val to = today.toString()
        return combine(
            weightLogDao.observeRange(from, to),
            mealEntryDao.observeRange(from, to),
            dailyTargetDao.observe(today.toString()),
        ) { weights, entries, target ->
            buildTrendData(window, today, weights, entries, target)
        }
    }
}
