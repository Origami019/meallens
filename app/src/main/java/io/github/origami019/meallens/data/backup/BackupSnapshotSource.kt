package io.github.origami019.meallens.data.backup

import androidx.room.withTransaction
import io.github.origami019.meallens.data.local.BodyMeasurementDao
import io.github.origami019.meallens.data.local.DailyTargetDao
import io.github.origami019.meallens.data.local.DishCacheDao
import io.github.origami019.meallens.data.local.FoodItemDao
import io.github.origami019.meallens.data.local.MealEntryDao
import io.github.origami019.meallens.data.local.MealLensDatabase
import io.github.origami019.meallens.data.local.MealPlanDao
import io.github.origami019.meallens.data.local.UserProfileDao
import io.github.origami019.meallens.data.local.WeightLogDao
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads the business tables in one Room transaction and builds the JSON snapshot.
 *
 * Photos are intentionally not read here: M7-01 only builds/encrypts the container;
 * M7-03 decides whether to include photo files.
 */
@Singleton
class BackupSnapshotSource @Inject constructor(
    private val database: MealLensDatabase,
    private val userProfileDao: UserProfileDao,
    private val weightLogDao: WeightLogDao,
    private val dailyTargetDao: DailyTargetDao,
    private val mealEntryDao: MealEntryDao,
    private val foodItemDao: FoodItemDao,
    private val mealPlanDao: MealPlanDao,
    private val dishCacheDao: DishCacheDao,
    private val bodyMeasurementDao: BodyMeasurementDao,
) {
    suspend fun capture(
        createdAt: String,
        appVersion: String = BackupJson.DEFAULT_APP_VERSION,
        deviceId: String,
        includesPhotos: Boolean = false,
        photoCount: Int = 0,
    ): BackupSnapshot = database.withTransaction {
        val tables = BackupTables(
            userProfile = userProfileDao.get(),
            weightLogs = weightLogDao.getAll(),
            dailyTargets = dailyTargetDao.getAll(),
            mealEntries = mealEntryDao.getAll(),
            foodItems = foodItemDao.getAll(),
            mealPlans = mealPlanDao.getAll(),
            dishCache = dishCacheDao.getAll(),
            bodyMeasurements = bodyMeasurementDao.getAll(),
        )
        BackupJson.createSnapshot(
            tables = tables,
            createdAt = createdAt,
            appVersion = appVersion,
            deviceId = deviceId,
            includesPhotos = includesPhotos,
            photoCount = photoCount,
        )
    }
}
