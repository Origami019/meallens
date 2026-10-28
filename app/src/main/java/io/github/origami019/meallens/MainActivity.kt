package io.github.origami019.meallens

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dagger.hilt.android.AndroidEntryPoint
import io.github.origami019.meallens.ui.MealLensRoot
import io.github.origami019.meallens.ui.theme.MealLensTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val systemDark = isSystemInDarkTheme()
            var darkTheme by rememberSaveable { mutableStateOf(systemDark) }
            var dynamicColor by rememberSaveable { mutableStateOf(true) }

            MealLensTheme(
                darkTheme = darkTheme,
                dynamicColor = dynamicColor,
            ) {
                MealLensRoot(
                    darkTheme = darkTheme,
                    dynamicColor = dynamicColor,
                    onToggleDarkTheme = { darkTheme = !darkTheme },
                    onToggleDynamicColor = { dynamicColor = !dynamicColor },
                )
            }
        }
    }
}
