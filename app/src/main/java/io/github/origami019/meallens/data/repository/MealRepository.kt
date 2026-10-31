package io.github.origami019.meallens.data.repository

import androidx.room.withTransaction
import io.github.origami019.meallens.data.local.EntrySource
import io.github.origami019.meallens.data.local.EntryStatus
import io.github.origami019.meallens.data.local.FoodItemDao
import io.github.origami019.meallens.data.local.FoodItemEntity
import io.github.origami019.meallens.data.local.MealEntryDao
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.local.MealLensDatabase
import io.github.origami019.meallens.data.local.MealType
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class MealRepository @Inject constructor(
    private val mealEntryDao: MealEntryDao,
    private val foodItemDao: FoodItemDao,
    private val database: MealLensDatabase,
) {
    fun observeDay(date: String): Flow<List<MealEntryEntity>> = mealEntryDao.observeByDate(date)

    suspend fun getEntry(id: String): MealEntryEntity? = mealEntryDao.get(id)

    suspend fun recentMeals(limit: Int = 8): List<MealEntryEntity> =
        mealEntryDao.recent(limit = limit * 4)
            .distinctBy { it.title.trim().lowercase() }
            .take(limit)

    suspend fun addManualMeal(
        date: String,
        mealType: MealType,
        title: String,
        kcal: Int,
        proteinG: Double,
        fatG: Double,
        carbG: Double,
    ) {
        val now = System.currentTimeMillis()
        val safeKcal = kcal.coerceAtLeast(0)
        mealEntryDao.upsert(
            MealEntryEntity(
                id = UUID.randomUUID().toString(),
                eatenAt = now,
                localDate = date,
                mealType = mealType,
                source = EntrySource.MANUAL,
                status = EntryStatus.CONFIRMED,
                title = title.trim(),
                kcal = safeKcal,
                kcalLow = safeKcal,
                kcalHigh = safeKcal,
                proteinG = proteinG.coerceAtLeast(0.0),
                fatG = fatG.coerceAtLeast(0.0),
                carbG = carbG.coerceAtLeast(0.0),
                confidence = 1.0,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    suspend fun updateManualMeal(
        id: String,
        mealType: MealType,
        title: String,
        kcal: Int,
        proteinG: Double,
        fatG: Double,
        carbG: Double,
    ): Boolean {
        val existing = mealEntryDao.get(id) ?: return false
        val safeKcal = kcal.coerceAtLeast(0)
        mealEntryDao.upsert(
            existing.copy(
                mealType = mealType,
                title = title.trim(),
                kcal = safeKcal,
                kcalLow = safeKcal,
                kcalHigh = safeKcal,
                proteinG = proteinG.coerceAtLeast(0.0),
                fatG = fatG.coerceAtLeast(0.0),
                carbG = carbG.coerceAtLeast(0.0),
                confidence = 1.0,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        return true
    }

    /**
     * Saves a photo meal and its items atomically. Photo files are copied by
     * the caller before this method; if the transaction fails, the caller
     * removes the copied files again.
     */
    suspend fun addPhotoMeal(
        entry: MealEntryEntity,
        items: List<FoodItemEntity>,
    ) {
        database.withTransaction {
            mealEntryDao.upsert(entry)
            foodItemDao.deleteByEntry(entry.id)
            foodItemDao.insertAll(items)
        }
    }

    suspend fun deleteMeal(id: String) {
        mealEntryDao.softDelete(id = id, at = System.currentTimeMillis())
    }

    suspend fun restoreMeal(id: String) {
        mealEntryDao.restore(id = id, at = System.currentTimeMillis())
    }
}
