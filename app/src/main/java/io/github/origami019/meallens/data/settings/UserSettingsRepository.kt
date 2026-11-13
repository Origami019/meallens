package io.github.origami019.meallens.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.origami019.meallens.domain.settings.WeightUnit
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "meallens_settings",
)

@Singleton
class UserSettingsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val weightUnitKey = stringPreferencesKey("weight_unit")

    val weightUnit: Flow<WeightUnit> = context.settingsDataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { preferences ->
            runCatching {
                WeightUnit.valueOf(preferences[weightUnitKey].orEmpty())
            }.getOrDefault(WeightUnit.KG)
        }

    suspend fun setWeightUnit(unit: WeightUnit) {
        context.settingsDataStore.edit { preferences ->
            preferences[weightUnitKey] = unit.name
        }
    }

    suspend fun clear() {
        context.settingsDataStore.edit { preferences ->
            preferences.clear()
        }
    }
}
