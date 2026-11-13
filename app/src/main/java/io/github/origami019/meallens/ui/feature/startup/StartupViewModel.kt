package io.github.origami019.meallens.ui.feature.startup

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.origami019.meallens.data.local.AppMetaDao
import io.github.origami019.meallens.data.local.UserProfileDao
import javax.inject.Inject
import kotlinx.coroutines.launch

sealed interface StartupState {
    data object Loading : StartupState
    data class NeedsDisclaimer(val hasProfile: Boolean) : StartupState
    data object NeedsOnboarding : StartupState
    data object Ready : StartupState
}

@HiltViewModel
class StartupViewModel @Inject constructor(
    private val appMetaDao: AppMetaDao,
    private val userProfileDao: UserProfileDao,
) : ViewModel() {
    var state by mutableStateOf<StartupState>(StartupState.Loading)
        private set

    init {
        viewModelScope.launch {
            val accepted = appMetaDao.get(DISCLAIMER_KEY) == DISCLAIMER_VERSION
            val hasProfile = userProfileDao.get() != null
            state = when {
                !accepted -> StartupState.NeedsDisclaimer(hasProfile)
                !hasProfile -> StartupState.NeedsOnboarding
                else -> StartupState.Ready
            }
        }
    }

    private companion object {
        const val DISCLAIMER_KEY = "disclaimer_version"
        const val DISCLAIMER_VERSION = "1"
    }
}
