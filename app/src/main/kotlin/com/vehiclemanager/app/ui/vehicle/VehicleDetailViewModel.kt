package com.vehiclemanager.app.ui.vehicle

import com.vehiclemanager.app.navigation.RouteArgs
import com.vehiclemanager.app.navigation.optionalArg
import com.vehiclemanager.app.navigation.requireArg
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vehiclemanager.app.ui.OFFLINE_SAVED_MESSAGE
import com.vehiclemanager.app.ui.SnackbarController
import com.vehiclemanager.domain.logic.Permissions
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.Role
import com.vehiclemanager.domain.model.Vehicle
import com.vehiclemanager.domain.model.VehicleStatus
import com.vehiclemanager.domain.model.WriteOutcome
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import com.vehiclemanager.domain.usecase.DeleteVehicleUseCase
import com.vehiclemanager.domain.usecase.LeaveVehicleUseCase
import com.vehiclemanager.domain.usecase.SaveVehicleUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VehicleDetailUiState(
    val isLoading: Boolean = true,
    val vehicle: Vehicle? = null,
    val myRole: Role? = null,
    val myUid: String = "",
    val selectedTab: Int = 0,
    val isBusy: Boolean = false,
) {
    val canEdit get() = Permissions.canEditVehicle(myRole)
    val canAddEntries get() = Permissions.canAddEntries(myRole)
    val canDelete get() = Permissions.canDelete(myRole)
}

sealed interface VehicleDetailEffect { data object Close : VehicleDetailEffect }

@HiltViewModel
class VehicleDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    vehicles: VehicleRepository,
    auth: AuthRepository,
    private val saveVehicle: SaveVehicleUseCase,
    private val deleteVehicle: DeleteVehicleUseCase,
    private val leaveVehicle: LeaveVehicleUseCase,
    private val snackbar: SnackbarController,
) : ViewModel() {
    val vehicleId = savedStateHandle.requireArg(RouteArgs.VEHICLE_ID)
    private val state = MutableStateFlow(VehicleDetailUiState(selectedTab = savedStateHandle.get<Int>(RouteArgs.TAB) ?: 0))
    val uiState: StateFlow<VehicleDetailUiState> = state.asStateFlow()
    private val effectChannel = Channel<VehicleDetailEffect>(Channel.BUFFERED)
    val effects: Flow<VehicleDetailEffect> = effectChannel.receiveAsFlow()
    private var closing = false

    init {
        combine(vehicles.observeVehicle(vehicleId), auth.currentUser) { v, user -> v to user }
            .onEach { (v, user) ->
                if (v == null) {
                    if (!closing) {
                        closing = true
                        snackbar.show("You no longer have access to this vehicle")
                        effectChannel.send(VehicleDetailEffect.Close)
                    }
                } else {
                    val uid = user?.uid.orEmpty()
                    state.update { it.copy(isLoading = false, vehicle = v, myRole = v.roleOf(uid), myUid = uid) }
                }
            }
            .catch { snackbar.show(it.message ?: "Couldn't load this vehicle") }
            .launchIn(viewModelScope)
    }

    fun selectTab(i: Int) = state.update { it.copy(selectedTab = i) }

    fun setStatus(status: VehicleStatus) {
        val v = state.value.vehicle ?: return
        viewModelScope.launch {
            saveVehicle(vehicleId, v.toDraft().copy(status = status))
                .onSuccess { if (it.outcome == WriteOutcome.QUEUED) snackbar.show(OFFLINE_SAVED_MESSAGE) }
                .onFailure { snackbar.show(it.message ?: "Couldn't change the status") }
        }
    }

    fun delete() = busy {
        deleteVehicle(vehicleId)
            .onSuccess {
                closing = true
                snackbar.show("Vehicle deleted")
                effectChannel.send(VehicleDetailEffect.Close)
            }
            .onFailure {
                snackbar.show(if (it is DomainException.NetworkRequired) "You need to be online to delete a vehicle" else it.message ?: "Couldn't delete")
            }
    }

    fun leave() = busy {
        leaveVehicle(vehicleId)
            .onSuccess {
                closing = true
                snackbar.show("You left ${state.value.vehicle?.name ?: "the vehicle"}")
                effectChannel.send(VehicleDetailEffect.Close)
            }
            .onFailure { snackbar.show(it.message ?: "Couldn't leave") }
    }

    private fun busy(block: suspend () -> Unit) {
        if (state.value.isBusy) return
        state.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            block()
            state.update { it.copy(isBusy = false) }
        }
    }
}
