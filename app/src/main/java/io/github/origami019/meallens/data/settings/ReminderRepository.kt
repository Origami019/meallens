package io.github.origami019.meallens.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.origami019.meallens.domain.reminder.ReminderEntry
import io.github.origami019.meallens.domain.reminder.ReminderSettings
import io.github.origami019.meallens.domain.reminder.ReminderTime
import io.github.origami019.meallens.domain.reminder.ReminderType
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.reminderDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "meallens_reminders",
)

@Singleton
class ReminderRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    val settings: Flow<ReminderSettings> = context.reminderDataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { preferences ->
            val defaults = ReminderSettings()
            ReminderType.entries.fold(defaults) { result, type ->
                result.withEntry(
                    type = type,
                    entry = ReminderEntry(
                        enabled = preferences[enabledKey(type)] ?: false,
                        time = ReminderTime(
                            hour = preferences[hourKey(type)] ?: defaults.entry(type).time.hour,
                            minute = preferences[minuteKey(type)] ?: defaults.entry(type).time.minute,
                        ),
                    ),
                )
            }
        }

    suspend fun load(): ReminderSettings = settings.first()

    suspend fun setEnabled(type: ReminderType, enabled: Boolean) {
        context.reminderDataStore.edit { it[enabledKey(type)] = enabled }
    }

    suspend fun setTime(type: ReminderType, time: ReminderTime) {
        context.reminderDataStore.edit {
            it[hourKey(type)] = time.hour
            it[minuteKey(type)] = time.minute
        }
    }

    suspend fun clear() {
        context.reminderDataStore.edit { it.clear() }
    }

    private fun enabledKey(type: ReminderType) = booleanPreferencesKey("${type.name.lowercase()}_enabled")
    private fun hourKey(type: ReminderType) = intPreferencesKey("${type.name.lowercase()}_hour")
    private fun minuteKey(type: ReminderType) = intPreferencesKey("${type.name.lowercase()}_minute")
}
