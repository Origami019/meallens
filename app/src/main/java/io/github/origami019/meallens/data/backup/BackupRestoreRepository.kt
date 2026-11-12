package io.github.origami019.meallens.data.backup

import android.content.Context
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.origami019.meallens.data.local.BodyMeasurementDao
import io.github.origami019.meallens.data.local.DailyTargetDao
import io.github.origami019.meallens.data.local.DishCacheDao
import io.github.origami019.meallens.data.local.FoodItemDao
import io.github.origami019.meallens.data.local.MealEntryDao
import io.github.origami019.meallens.data.local.MealLensDatabase
import io.github.origami019.meallens.data.local.MealPlanDao
import io.github.origami019.meallens.data.local.UserProfileDao
import io.github.origami019.meallens.data.local.WeightLogDao
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class BackupRestoreResult(
    val counts: Map<String, Int>,
    val photosRestored: Int,
    val photosMissing: Int,
    val schemaVersion: Int,
)

/**
 * Replaces the local business tables with an opened backup or a merged table
 * set. Credentials, AI call history, and app_meta are deliberately preserved.
 */
@Singleton
class BackupRestoreRepository @Inject constructor(
    @ApplicationContext private val context: Context,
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
    suspend fun restore(contents: BackupContents): BackupRestoreResult {
        val tables = BackupDeserializer.parse(contents.dataJson)
        return replace(
            tables = tables,
            photos = contents.photos,
            thumbs = contents.thumbs,
            keepMissingPhotos = false,
        )
    }

    suspend fun replace(
        tables: BackupTables,
        photos: Map<String, ByteArray>,
        thumbs: Map<String, ByteArray>,
        keepMissingPhotos: Boolean,
    ): BackupRestoreResult {
        val photoDir = File(context.filesDir, "meal_photos").apply { mkdirs() }
        val photoMap = photos.mapKeys { it.key.substringAfterLast('/').substringBefore("_photo") }
        val thumbMap = thumbs.mapKeys { it.key.substringAfterLast('/').substringBefore("_thumb") }
        val restoredPhotos = mutableSetOf<String>()
        var missingPhotos = 0
        val entries = tables.mealEntries.map { entry ->
            val photo = photoMap[entry.id]
            val thumb = thumbMap[entry.id]
            val photoFile = photo?.let { bytes ->
                File(photoDir, "${entry.id}_photo.jpg").also { it.writeBytes(bytes) }
            }
            val thumbFile = thumb?.let { bytes ->
                File(photoDir, "${entry.id}_thumb.jpg").also { it.writeBytes(bytes) }
            }
            if (photo != null) {
                restoredPhotos += entry.id
            } else if (entry.photoPath != null) {
                val localPhotoExists = keepMissingPhotos && File(entry.photoPath).isFile
                if (!localPhotoExists) missingPhotos++
            }
            entry.copy(
                photoPath = photoFile?.absolutePath
                    ?: entry.photoPath?.takeIf { keepMissingPhotos && File(it).isFile },
                thumbPath = thumbFile?.absolutePath
                    ?: entry.thumbPath?.takeIf { keepMissingPhotos && File(it).isFile },
            )
        }

        database.withTransaction {
            foodItemDao.clearAll()
            mealEntryDao.clearAll()
            mealPlanDao.clearAll()
            dailyTargetDao.clearAll()
            weightLogDao.clearAll()
            bodyMeasurementDao.clearAll()
            dishCacheDao.clearAll()
            userProfileDao.clearAll()

            tables.userProfile?.let { userProfileDao.upsert(it) }
            tables.weightLogs.forEach { weightLogDao.upsert(it) }
            tables.dailyTargets.forEach { dailyTargetDao.upsert(it) }
            entries.forEach { mealEntryDao.upsert(it) }
            if (tables.foodItems.isNotEmpty()) foodItemDao.insertAll(tables.foodItems)
            if (tables.mealPlans.isNotEmpty()) mealPlanDao.insertAll(tables.mealPlans)
            tables.dishCache.forEach { dishCacheDao.upsert(it) }
            tables.bodyMeasurements.forEach { bodyMeasurementDao.insert(it) }
        }

        return BackupRestoreResult(
            counts = tables.counts(),
            photosRestored = restoredPhotos.size,
            photosMissing = missingPhotos,
            schemaVersion = BackupJson.SCHEMA_VERSION,
        )
    }
}
