package com.vehiclemanager.app.ui.vehicleform

import com.vehiclemanager.app.navigation.RouteArgs
import com.vehiclemanager.app.navigation.optionalArg
import com.vehiclemanager.app.navigation.requireArg
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vehiclemanager.app.ui.OFFLINE_SAVED_MESSAGE
import com.vehiclemanager.app.ui.SnackbarController
import com.vehiclemanager.domain.logic.Odometer
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.Field
import com.vehiclemanager.domain.model.FuelType
import com.vehiclemanager.domain.model.VehicleCategory
import com.vehiclemanager.domain.model.VehicleDraft
import com.vehiclemanager.domain.model.VehicleStatus
import com.vehiclemanager.domain.model.WriteOutcome
import com.vehiclemanager.domain.repository.VehicleRepository
import com.vehiclemanager.domain.usecase.SaveVehicleUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VehicleFormUiState(
    val isEdit: Boolean,
    val isLoading: Boolean,
    val name: String = "",
    val regNumber: String = "",
    val category: VehicleCategory = VehicleCategory.CAR,
    val fuelType: FuelType = FuelType.PETROL,
    val odometerText: String = "",
    val status: VehicleStatus = VehicleStatus.ACTIVE,
    val errors: Map<Field, String> = emptyMap(),
    val isSaving: Boolean = false,
)

sealed interface VehicleFormEffect {
    data class Saved(val vehicleId: String, val created: Boolean) : VehicleFormEffect
}

@HiltViewModel
class VehicleFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val vehicles: VehicleRepository,
    private val saveVehicle: SaveVehicleUseCase,
    private val snackbar: SnackbarController,
) : ViewModel() {
    private val vehicleId: String? = savedStateHandle.optionalArg(RouteArgs.VEHICLE_ID)
    private val state = MutableStateFlow(VehicleFormUiState(isEdit = vehicleId != null, isLoading = vehicleId != null))
    val uiState: StateFlow<VehicleFormUiState> = state.asStateFlow()
    private val effectChannel = Channel<VehicleFormEffect>(Channel.BUFFERED)
    val effects: Flow<VehicleFormEffect> = effectChannel.receiveAsFlow()

    init {
        if (vehicleId != null) viewModelScope.launch {
            val v = vehicles.observeVehicle(vehicleId).first()
            state.update {
                if (v == null) it.copy(isLoading = false)
                else it.copy(isLoading = false, name = v.name, regNumber = v.regNumber, category = v.category,
                    fuelType = v.fuelType, odometerText = v.odometerKm.toString(), status = v.status)
            }
        }
    }

    fun onName(v: String) = state.update { it.copy(name = v, errors = it.errors - Field.NAME) }
    fun onRegNumber(v: String) = state.update { it.copy(regNumber = v.uppercase(), errors = it.errors - Field.REG_NUMBER) }
    fun onCategory(v: VehicleCategory) = state.update { it.copy(category = v) }
    fun onFuel(v: FuelType) = state.update { it.copy(fuelType = v) }
    fun onOdometer(v: String) = state.update { it.copy(odometerText = v.filter { c -> c.isDigit() || c == ',' }, errors = it.errors - Field.ODOMETER) }
    fun onStatus(v: VehicleStatus) = state.update { it.copy(status = v) }

    fun save() {
        val s = state.value
        if (s.isSaving) return
        val km = Odometer.parse(s.odometerText)
        if (km == null) {
            state.update { it.copy(errors = it.errors + (Field.ODOMETER to "Enter the current reading")) }
            return
        }
        state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val result = saveVehicle(vehicleId, VehicleDraft(s.name, s.regNumber, s.category, s.fuelType, km, s.status))
            state.update { it.copy(isSaving = false) }
            result.onSuccess { created ->
                if (created.outcome == WriteOutcome.QUEUED) snackbar.show(OFFLINE_SAVED_MESSAGE)
                effectChannel.send(VehicleFormEffect.Saved(created.id, created = vehicleId == null))
            }.onFailure { e ->
                if (e is DomainException.Validation) state.update { st -> st.copy(errors = e.errors.associate { it.field to it.message }) }
                else snackbar.show(e.message ?: "Couldn't save")
            }
        }
    }
}
