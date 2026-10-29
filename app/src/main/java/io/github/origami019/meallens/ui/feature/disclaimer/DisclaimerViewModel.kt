package io.github.origami019.meallens.ui.feature.disclaimer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.origami019.meallens.data.local.AppMetaDao
import io.github.origami019.meallens.data.local.AppMetaEntity
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class DisclaimerViewModel @Inject constructor(
    private val appMetaDao: AppMetaDao,
) : ViewModel() {
    var accepted by mutableStateOf<Boolean?>(null)
        private set

    var saving by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            accepted = appMetaDao.get(KEY) == VERSION
        }
    }

    fun accept() {
        if (saving) return
        saving = true
        viewModelScope.launch {
            appMetaDao.upsert(AppMetaEntity(KEY, VERSION))
            accepted = true
            saving = false
        }
    }

    companion object {
        private const val KEY = "disclaimer_version"
        private const val VERSION = "1"
    }
}
