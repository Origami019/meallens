package io.github.origami019.meallens.ui.feature.about

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.data.local.MealLensDatabase
import io.github.origami019.meallens.data.reminder.ReminderScheduler
import io.github.origami019.meallens.data.repository.BackupConfigRepository
import io.github.origami019.meallens.data.settings.ReminderRepository
import io.github.origami019.meallens.data.settings.UserSettingsRepository
import io.github.origami019.meallens.domain.secret.SecretStore
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class AboutViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: MealLensDatabase,
    private val userSettingsRepository: UserSettingsRepository,
    private val reminderRepository: ReminderRepository,
    private val reminderScheduler: ReminderScheduler,
    private val backupConfigRepository: BackupConfigRepository,
    private val secretStore: SecretStore,
) : ViewModel() {

    var isClearing by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    var cleared by mutableStateOf(false)
        private set

    fun clearAll() {
        if (isClearing) return
        viewModelScope.launch {
            isClearing = true
            error = null
            cleared = false
            runCatching {
                withContext(Dispatchers.IO) {
                    database.clearAllTables()
                    userSettingsRepository.clear()
                    reminderScheduler.cancelAll()
                    reminderRepository.clear()
                    backupConfigRepository.clear()
                    AiProvider.entries.forEach { provider ->
                        secretStore.clearApiKey(provider)
                    }
                    File(context.filesDir, "meal_photos").deleteRecursively()
                    File(context.cacheDir, "meal_images").deleteRecursively()
                }
            }.onSuccess {
                cleared = true
            }.onFailure {
                error = it.message ?: "未知错误"
            }
            isClearing = false
        }
    }
}
