package io.github.origami019.meallens.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        WeightLogEntity::class,
        DailyTargetEntity::class,
        MealEntryEntity::class,
        FoodItemEntity::class,
        MealPlanEntity::class,
        DishCacheEntity::class,
        AiCallEntity::class,
        BackupConfigEntity::class,
        BodyMeasurementEntity::class,
        AppMetaEntity::class,
    ],
    version = 4,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
    ],
)
abstract class MealLensDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun weightLogDao(): WeightLogDao
    abstract fun dailyTargetDao(): DailyTargetDao
    abstract fun mealEntryDao(): MealEntryDao
    abstract fun foodItemDao(): FoodItemDao
    abstract fun mealPlanDao(): MealPlanDao
    abstract fun dishCacheDao(): DishCacheDao
    abstract fun aiCallDao(): AiCallDao
    abstract fun backupConfigDao(): BackupConfigDao
    abstract fun bodyMeasurementDao(): BodyMeasurementDao
    abstract fun appMetaDao(): AppMetaDao
}
