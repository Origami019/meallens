package io.github.origami019.meallens.ui.feature.startup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import io.github.origami019.meallens.R
import io.github.origami019.meallens.ui.feature.disclaimer.DisclaimerRoute

@Composable
fun StartupRoute(
    onReady: () -> Unit,
    onNeedsOnboarding: () -> Unit,
    viewModel: StartupViewModel = hiltViewModel(),
) {
    when (val state = viewModel.state) {
        StartupState.Loading -> StartupLoading()
        StartupState.Ready -> {
            LaunchedEffect(Unit) { onReady() }
            StartupLoading()
        }

        StartupState.NeedsOnboarding -> {
            LaunchedEffect(Unit) { onNeedsOnboarding() }
            StartupLoading()
        }

        is StartupState.NeedsDisclaimer -> {
            DisclaimerRoute(
                onExit = onReady,
                onAccepted = {
                    if (state.hasProfile) onReady() else onNeedsOnboarding()
                },
            )
        }
    }
}

@Composable
private fun StartupLoading() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Text(
            text = stringResource(R.string.startup_loading),
            modifier = Modifier.padding(top = 16.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
