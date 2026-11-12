package io.github.origami019.meallens

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import io.github.origami019.meallens.data.backup.SyncManager
import io.github.origami019.meallens.data.settings.UserSettingsRepository
import io.github.origami019.meallens.domain.settings.WeightUnit
import io.github.origami019.meallens.ui.MealLensRoot
import io.github.origami019.meallens.ui.settings.LocalWeightUnit
import io.github.origami019.meallens.ui.theme.MealLensTheme
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var userSettingsRepository: UserSettingsRepository

    @Inject
    lateinit var syncManager: SyncManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { syncManager.syncNow(force = false) }
        }
        setContent {
            val systemDark = isSystemInDarkTheme()
            var darkTheme by rememberSaveable { mutableStateOf(systemDark) }
            var dynamicColor by rememberSaveable { mutableStateOf(true) }
            val weightUnit by userSettingsRepository.weightUnit.collectAsState(initial = WeightUnit.KG)
            val scope = rememberCoroutineScope()

            CompositionLocalProvider(LocalWeightUnit provides weightUnit) {
                MealLensTheme(
                    darkTheme = darkTheme,
                    dynamicColor = dynamicColor,
                ) {
                    MealLensRoot(
                        darkTheme = darkTheme,
                        dynamicColor = dynamicColor,
                        onToggleDarkTheme = { darkTheme = !darkTheme },
                        onToggleDynamicColor = { dynamicColor = !dynamicColor },
                        onSelectWeightUnit = { unit ->
                            scope.launch {
                                userSettingsRepository.setWeightUnit(unit)
                            }
                        },
                    )
                }
            }
        }
    }
}
