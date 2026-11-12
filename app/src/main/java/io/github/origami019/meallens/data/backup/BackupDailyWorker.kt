package io.github.origami019.meallens.data.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.github.origami019.meallens.MealLensApplication

class BackupDailyWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext as MealLensApplication,
            BackupWorkerEntryPoint::class.java,
        )
        return runCatching {
            entryPoint.syncManager().syncNow(force = true)
            Result.success()
        }.getOrElse { Result.retry() }
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface BackupWorkerEntryPoint {
    fun syncManager(): SyncManager
}
