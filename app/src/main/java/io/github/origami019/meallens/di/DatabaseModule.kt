package io.github.origami019.meallens.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.origami019.meallens.data.local.AiCallDao
import io.github.origami019.meallens.data.local.AppMetaDao
import io.github.origami019.meallens.data.local.BackupConfigDao
import io.github.origami019.meallens.data.local.BodyMeasurementDao
import io.github.origami019.meallens.data.local.DailyTargetDao
import io.github.origami019.meallens.data.local.DishCacheDao
import io.github.origami019.meallens.data.local.FoodItemDao
import io.github.origami019.meallens.data.local.MealEntryDao
import io.github.origami019.meallens.data.local.MealLensDatabase
import io.github.origami019.meallens.data.local.MealPlanDao
import io.github.origami019.meallens.data.local.UserProfileDao
import io.github.origami019.meallens.data.local.WeightLogDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): MealLensDatabase = Room.databaseBuilder(
        context,
        MealLensDatabase::class.java,
        "meallens.db",
    ).build()

    @Provides
    fun provideUserProfileDao(database: MealLensDatabase): UserProfileDao = database.userProfileDao()

    @Provides
    fun provideWeightLogDao(database: MealLensDatabase): WeightLogDao = database.weightLogDao()

    @Provides
    fun provideDailyTargetDao(database: MealLensDatabase): DailyTargetDao = database.dailyTargetDao()

    @Provides
    fun provideMealEntryDao(database: MealLensDatabase): MealEntryDao = database.mealEntryDao()

    @Provides
    fun provideFoodItemDao(database: MealLensDatabase): FoodItemDao = database.foodItemDao()

    @Provides
    fun provideMealPlanDao(database: MealLensDatabase): MealPlanDao = database.mealPlanDao()

    @Provides
    fun provideDishCacheDao(database: MealLensDatabase): DishCacheDao = database.dishCacheDao()

    @Provides
    fun provideAiCallDao(database: MealLensDatabase): AiCallDao = database.aiCallDao()

    @Provides
    fun provideBackupConfigDao(database: MealLensDatabase): BackupConfigDao = database.backupConfigDao()

    @Provides
    fun provideBodyMeasurementDao(database: MealLensDatabase): BodyMeasurementDao = database.bodyMeasurementDao()

    @Provides
    fun provideAppMetaDao(database: MealLensDatabase): AppMetaDao = database.appMetaDao()
}
