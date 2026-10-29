package io.github.origami019.meallens.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val sex: Sex,
    val birthYear: Int,
    val heightCm: Double,
    val currentWeightKg: Double,
    val targetWeightKg: Double,
    val bodyFatPct: Double? = null,
    val activityLevel: ActivityLevel,
    val pace: Pace,
    val allergiesJson: String = "[]",
    val dislikesJson: String = "[]",
    val maxPrepMin: Int = 30,
    val cookingSkill: String = "BEGINNER",
    val mealSplitJson: String = "[30,40,30]",
    val units: String = "METRIC",
    val calorieAdjustmentKcal: Int = 0,
    val dayStartHour: Int = 0,
    @ColumnInfo(defaultValue = "OUTSIDE") val diningMode: DiningMode = DiningMode.OUTSIDE,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "weight_log",
    indices = [Index(value = ["date"], unique = true)],
)
data class WeightLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val weightKg: Double,
    val note: String? = null,
    val createdAt: Long,
)

@Entity(tableName = "daily_target")
data class DailyTargetEntity(
    @PrimaryKey val date: String,
    val bmr: Double,
    val tdee: Double,
    val deficitKcal: Double,
    val kcalTarget: Int,
    val proteinG: Int,
    val fatG: Int,
    val carbG: Int,
    val fiberG: Int,
    val splitJson: String,
    val rateKgWeek: Double,
    val formulaVersion: String,
    val source: String,
    val createdAt: Long,
)

@Entity(
    tableName = "meal_entry",
    indices = [
        Index(value = ["localDate"]),
        Index(value = ["mealType"]),
        Index(value = ["planId"]),
    ],
)
data class MealEntryEntity(
    @PrimaryKey val id: String,
    val eatenAt: Long,
    val localDate: String,
    val mealType: MealType,
    val source: EntrySource,
    val status: EntryStatus,
    val photoPath: String? = null,
    val thumbPath: String? = null,
    val title: String,
    val kcal: Int,
    val kcalLow: Int,
    val kcalHigh: Int,
    val proteinG: Double,
    val fatG: Double,
    val carbG: Double,
    val confidence: Double = 0.0,
    val planId: Long? = null,
    val aiCallId: Long? = null,
    val note: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
)

@Entity(
    tableName = "food_item",
    foreignKeys = [
        ForeignKey(
            entity = MealEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["entryId"])],
)
data class FoodItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryId: String,
    val name: String,
    val grams: Double,
    val kcal: Double,
    val proteinG: Double,
    val fatG: Double,
    val carbG: Double,
    val confidence: Double? = null,
    val source: String,
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "meal_plan",
    indices = [Index(value = ["date", "mealType", "optionIndex"], unique = true)],
)
data class MealPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val mealType: MealType,
    val optionIndex: Int,
    val title: String,
    val kcal: Int,
    val proteinG: Double,
    val fatG: Double,
    val carbG: Double,
    val prepMin: Int,
    val ingredientsJson: String,
    val stepsJson: String,
    val why: String,
    val source: PlanSource,
    val model: String? = null,
    val promptVersion: String? = null,
    val adoptedEntryId: String? = null,
    val createdAt: Long,
)

@Entity(
    tableName = "dish_cache",
    indices = [Index(value = ["normalizedName"], unique = true)],
)
data class DishCacheEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val normalizedName: String,
    val displayName: String,
    val aliasesJson: String = "[]",
    val per100gJson: String,
    val defaultGrams: Double,
    val correctionFactor: Double = 1.0,
    val useCount: Int = 0,
    val lastUsedAt: Long,
)

@Entity(tableName = "ai_call")
data class AiCallEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: AiRole,
    val provider: AiProvider,
    val model: String,
    val promptVersion: String,
    val tokensIn: Int? = null,
    val tokensOut: Int? = null,
    val latencyMs: Long,
    val status: String,
    val errorCode: String? = null,
    val entryId: String? = null,
    val planDate: String? = null,
    val createdAt: Long,
)

@Entity(tableName = "backup_config")
data class BackupConfigEntity(
    @PrimaryKey val id: Int = 1,
    val url: String,
    val username: String,
    val remotePath: String = "MealLens",
    val includePhotos: Boolean = false,
    val autoEnabled: Boolean = false,
    val lastBackupAt: Long? = null,
    val lastStatus: String? = null,
    val lastError: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)
