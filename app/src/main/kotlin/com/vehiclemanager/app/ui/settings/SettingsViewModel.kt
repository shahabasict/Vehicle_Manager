package com.vehiclemanager.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vehiclemanager.app.auth.SampleData
import com.vehiclemanager.app.auth.SignOutAction
import com.vehiclemanager.app.ui.SnackbarController
import com.vehiclemanager.domain.model.AppUser
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val user: AppUser? = null,
    val remindersEnabled: Boolean = true,
    val sampleDataAvailable: Boolean = false,
    val isLoadingSample: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    auth: AuthRepository,
    private val settings: SettingsRepository,
    private val signOutAction: SignOutAction,
    private val sampleData: SampleData,
    private val snackbar: SnackbarController,
) : ViewModel() {
    private val loadingSample = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(auth.currentUser, settings.remindersEnabled, loadingSample) { user, enabled, loading ->
        SettingsUiState(user, enabled, sampleData.available, loading)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState(sampleDataAvailable = sampleData.available))

    fun setReminders(enabled: Boolean) {
        viewModelScope.launch { settings.setRemindersEnabled(enabled) }
    }

    fun signOut() {
        viewModelScope.launch { signOutAction.signOut() }
    }

    fun loadSampleData() {
        if (loadingSample.value) return
        loadingSample.value = true
        viewModelScope.launch {
            runCatching { sampleData.load() }
                .onSuccess { snackbar.show("Sample data loaded") }
                .onFailure { snackbar.show("Couldn't load sample data: ${it.message}") }
            loadingSample.value = false
        }
    }
}
