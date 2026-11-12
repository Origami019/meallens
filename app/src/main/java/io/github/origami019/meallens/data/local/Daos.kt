package io.github.origami019.meallens.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observe(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun get(): UserProfileEntity?

    @Upsert
    suspend fun upsert(profile: UserProfileEntity)

    @Query("DELETE FROM user_profile")
    suspend fun clearAll()
}

@Dao
interface WeightLogDao {
    @Query("SELECT * FROM weight_log WHERE date BETWEEN :from AND :to ORDER BY date")
    fun observeRange(from: String, to: String): Flow<List<WeightLogEntity>>

    @Query("SELECT * FROM weight_log ORDER BY date DESC LIMIT 1")
    suspend fun latest(): WeightLogEntity?

    @Query("SELECT * FROM weight_log ORDER BY date, id")
    suspend fun getAll(): List<WeightLogEntity>

    @Query("SELECT * FROM weight_log WHERE date = :date LIMIT 1")
    suspend fun getByDate(date: String): WeightLogEntity?

    @Query("SELECT * FROM weight_log WHERE date BETWEEN :from AND :to ORDER BY date")
    suspend fun getRange(from: String, to: String): List<WeightLogEntity>

    @Upsert
    suspend fun upsert(weight: WeightLogEntity)

    @Query("DELETE FROM weight_log WHERE date = :date")
    suspend fun deleteByDate(date: String)

    @Query("DELETE FROM weight_log")
    suspend fun clearAll()
}

@Dao
interface DailyTargetDao {
    @Query("SELECT * FROM daily_target WHERE date = :date")
    fun observe(date: String): Flow<DailyTargetEntity?>

    @Query("SELECT * FROM daily_target WHERE date = :date")
    suspend fun get(date: String): DailyTargetEntity?

    @Query("SELECT * FROM daily_target WHERE date BETWEEN :from AND :to ORDER BY date")
    suspend fun getRange(from: String, to: String): List<DailyTargetEntity>

    @Query("SELECT * FROM daily_target ORDER BY date")
    suspend fun getAll(): List<DailyTargetEntity>

    @Upsert
    suspend fun upsert(target: DailyTargetEntity)

    @Query("DELETE FROM daily_target")
    suspend fun clearAll()
}

@Dao
interface MealEntryDao {
    @Query("SELECT * FROM meal_entry WHERE localDate = :date AND deletedAt IS NULL ORDER BY eatenAt")
    fun observeByDate(date: String): Flow<List<MealEntryEntity>>

    @Query(
        "SELECT DISTINCT localDate FROM meal_entry " +
            "WHERE localDate BETWEEN :from AND :to AND deletedAt IS NULL",
    )
    fun observeDatesInRange(from: String, to: String): Flow<List<String>>

    @Query(
        "SELECT * FROM meal_entry " +
            "WHERE localDate BETWEEN :from AND :to AND deletedAt IS NULL ORDER BY localDate, eatenAt",
    )
    fun observeRange(from: String, to: String): Flow<List<MealEntryEntity>>

    @Query("SELECT * FROM meal_entry WHERE id = :id AND deletedAt IS NULL")
    suspend fun get(id: String): MealEntryEntity?

    @Query("SELECT * FROM meal_entry WHERE deletedAt IS NULL ORDER BY eatenAt DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<MealEntryEntity>

    @Query("SELECT * FROM meal_entry ORDER BY localDate, eatenAt")
    suspend fun getAll(): List<MealEntryEntity>

    @Upsert
    suspend fun upsert(entry: MealEntryEntity)

    @Query("UPDATE meal_entry SET deletedAt = :at, updatedAt = :at WHERE id = :id")
    suspend fun softDelete(id: String, at: Long)

    @Query("UPDATE meal_entry SET deletedAt = NULL, updatedAt = :at WHERE id = :id")
    suspend fun restore(id: String, at: Long)

    @Query("DELETE FROM meal_entry WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purgeDeletedBefore(before: Long)

    @Query("DELETE FROM meal_entry")
    suspend fun clearAll()
}

@Dao
interface FoodItemDao {
    @Query("SELECT * FROM food_item WHERE entryId = :entryId ORDER BY sortOrder, id")
    fun observeByEntry(entryId: String): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM food_item ORDER BY entryId, sortOrder, id")
    suspend fun getAll(): List<FoodItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<FoodItemEntity>)

    @Query("DELETE FROM food_item WHERE entryId = :entryId")
    suspend fun deleteByEntry(entryId: String)

    @Query("DELETE FROM food_item")
    suspend fun clearAll()
}

@Dao
interface MealPlanDao {
    @Query("SELECT * FROM meal_plan WHERE date = :date ORDER BY mealType, optionIndex")
    fun observeByDate(date: String): Flow<List<MealPlanEntity>>

    @Query("SELECT * FROM meal_plan WHERE date = :date ORDER BY mealType, optionIndex")
    suspend fun getByDate(date: String): List<MealPlanEntity>

    @Query("SELECT * FROM meal_plan ORDER BY date, mealType, optionIndex")
    suspend fun getAll(): List<MealPlanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(plans: List<MealPlanEntity>)

    @Query("UPDATE meal_plan SET adoptedEntryId = :entryId WHERE id = :planId")
    suspend fun markAdopted(planId: Long, entryId: String)

    @Query("UPDATE meal_plan SET adoptedEntryId = NULL WHERE id = :planId")
    suspend fun clearAdopted(planId: Long)

    @Query("UPDATE meal_plan SET adoptedEntryId = NULL WHERE date = :date AND mealType = :mealType")
    suspend fun clearAdoptedForMeal(date: String, mealType: MealType)

    @Query("DELETE FROM meal_plan WHERE date = :date")
    suspend fun deleteByDate(date: String)

    @Query("DELETE FROM meal_plan")
    suspend fun clearAll()
}

@Dao
interface DishCacheDao {
    @Query("SELECT * FROM dish_cache ORDER BY lastUsedAt DESC LIMIT 20")
    fun observeRecent(): Flow<List<DishCacheEntity>>

    @Query("SELECT * FROM dish_cache WHERE normalizedName = :name")
    suspend fun get(name: String): DishCacheEntity?

    @Query("SELECT * FROM dish_cache ORDER BY normalizedName")
    suspend fun getAll(): List<DishCacheEntity>

    @Upsert
    suspend fun upsert(dish: DishCacheEntity)

    @Query("DELETE FROM dish_cache")
    suspend fun clearAll()
}

data class AiUsageSummary(
    val calls: Int,
    val tokensIn: Long,
    val tokensOut: Long,
)

@Dao
interface AiCallDao {
    @Query("SELECT * FROM ai_call ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<AiCallEntity>>

    @Query("SELECT COUNT(*) FROM ai_call WHERE createdAt >= :since")
    suspend fun countSince(since: Long): Int

    @Query(
        """
        SELECT COUNT(*) AS calls,
               COALESCE(SUM(tokensIn), 0) AS tokensIn,
               COALESCE(SUM(tokensOut), 0) AS tokensOut
        FROM ai_call
        WHERE createdAt >= :since
        """,
    )
    suspend fun usageSince(since: Long): AiUsageSummary

    @Insert
    suspend fun insert(call: AiCallEntity): Long
}

@Dao
interface BackupConfigDao {
    @Query("SELECT * FROM backup_config WHERE id = 1")
    fun observe(): Flow<BackupConfigEntity?>

    @Query("SELECT * FROM backup_config WHERE id = 1")
    suspend fun get(): BackupConfigEntity?

    @Upsert
    suspend fun upsert(config: BackupConfigEntity)
}
