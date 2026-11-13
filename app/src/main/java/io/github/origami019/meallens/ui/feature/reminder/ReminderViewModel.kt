package io.github.origami019.meallens.ui.feature.reminder

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.origami019.meallens.data.reminder.ReminderNotifier
import io.github.origami019.meallens.data.reminder.ReminderScheduler
import io.github.origami019.meallens.data.settings.ReminderRepository
import io.github.origami019.meallens.domain.reminder.ReminderSettings
import io.github.origami019.meallens.domain.reminder.ReminderTime
import io.github.origami019.meallens.domain.reminder.ReminderType
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ReminderViewModel @Inject constructor(
    private val repository: ReminderRepository,
    private val scheduler: ReminderScheduler,
    private val notifier: ReminderNotifier,
) : ViewModel() {
    val settings = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReminderSettings(),
    )

    var hasNotificationPermission by mutableStateOf(notifier.canNotify())
        private set

    fun refreshPermission() {
        hasNotificationPermission = notifier.canNotify()
    }

    fun setEnabled(type: ReminderType, enabled: Boolean) {
        viewModelScope.launch {
            repository.setEnabled(type, enabled)
            scheduler.scheduleAll(repository.load())
            refreshPermission()
        }
    }

    fun setTime(type: ReminderType, hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.setTime(type, ReminderTime(hour, minute))
            scheduler.scheduleAll(repository.load())
        }
    }
}
