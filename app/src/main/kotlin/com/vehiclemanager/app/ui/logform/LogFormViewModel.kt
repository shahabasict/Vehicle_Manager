package com.vehiclemanager.app.ui.logform

import com.vehiclemanager.app.navigation.RouteArgs
import com.vehiclemanager.app.navigation.optionalArg
import com.vehiclemanager.app.navigation.requireArg
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vehiclemanager.app.navigation.LogFormRoute
import com.vehiclemanager.app.ui.OFFLINE_SAVED_MESSAGE
import com.vehiclemanager.app.ui.SnackbarController
import com.vehiclemanager.app.ui.common.FormMode
import com.vehiclemanager.app.ui.complianceform.FormEffect
import com.vehiclemanager.domain.logic.Money
import com.vehiclemanager.domain.logic.Odometer
import com.vehiclemanager.domain.logic.Permissions
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.Field
import com.vehiclemanager.domain.model.LogCategory
import com.vehiclemanager.domain.model.LogDraft
import com.vehiclemanager.domain.model.LogEntry
import com.vehiclemanager.domain.model.WriteOutcome
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.LogRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import com.vehiclemanager.domain.usecase.DeleteEntryUseCase
import com.vehiclemanager.domain.usecase.SaveLogEntryUseCase
import com.vehiclemanager.domain.util.Clock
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
import java.time.LocalDate
import javax.inject.Inject

data class LogFormUiState(
    val isLoading: Boolean = true,
    val mode: FormMode = FormMode.CREATE,
    val category: LogCategory = LogCategory.SERVICE,
    val title: String = "",
    val date: LocalDate = LocalDate.MIN,
    val odometerText: String = "",
    val amountText: String = "",
    val vendor: String = "",
    val notes: String = "",
    val currentOdometerKm: Long = 0,
    val loggedByName: String = "",
    val canDelete: Boolean = false,
    val errors: Map<Field, String> = emptyMap(),
    val isSaving: Boolean = false,
)

fun titleSuggestions(category: LogCategory): List<String> = when (category) {
    LogCategory.SERVICE -> listOf("Periodic service", "Oil change", "Brake service")
    LogCategory.ALIGNMENT -> listOf("Wheel alignment", "Alignment and balancing", "Tyre rotation")
    LogCategory.WASH -> listOf("Full wash", "Exterior wash", "Interior cleaning")
    LogCategory.GENERAL -> listOf("Tyres", "Battery", "Insurance premium", "Repair")
}

@HiltViewModel
class LogFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val vehicles: VehicleRepository,
    private val logs: LogRepository,
    private val auth: AuthRepository,
    private val saveLog: SaveLogEntryUseCase,
    private val deleteEntry: DeleteEntryUseCase,
    private val snackbar: SnackbarController,
    private val clock: Clock,
) : ViewModel() {
    private val route = LogFormRoute(savedStateHandle.requireArg(RouteArgs.VEHICLE_ID), savedStateHandle.optionalArg(RouteArgs.LOG_ID))
    private val state = MutableStateFlow(LogFormUiState(date = clock.today()))
    val uiState: StateFlow<LogFormUiState> = state.asStateFlow()
    private val effectChannel = Channel<FormEffect>(Channel.BUFFERED)
    val effects: Flow<FormEffect> = effectChannel.receiveAsFlow()
    private var existing: LogEntry? = null

    init { viewModelScope.launch { load() } }

    private suspend fun load() {
        val vehicle = vehicles.observeVehicle(route.vehicleId).first() ?: run { effectChannel.send(FormEffect.Close); return }
        val uid = auth.currentUser.value?.uid.orEmpty()
        val role = vehicle.roleOf(uid)
        val entry = route.logId?.let { id -> logs.observeLogs(route.vehicleId).first().firstOrNull { it.id == id } }
        existing = entry
        if (entry != null) {
            val mode = if (Permissions.canEditEntry(role, entry.loggedByUid, uid)) FormMode.EDIT else FormMode.READ_ONLY
            state.value = LogFormUiState(
                isLoading = false, mode = mode, category = entry.category, title = entry.title, date = entry.performedAt,
                odometerText = entry.odometerKm?.toString().orEmpty(), amountText = Money.toInputText(entry.costPaise),
                vendor = entry.vendor, notes = entry.notes, currentOdometerKm = vehicle.odometerKm,
                loggedByName = entry.loggedByName, canDelete = mode == FormMode.EDIT && Permissions.canDelete(role),
            )
        } else {
            val canAdd = Permissions.canAddEntries(role)
            if (!canAdd) snackbar.show("Viewers can't add logs")
            state.update {
                it.copy(isLoading = false, mode = if (canAdd) FormMode.CREATE else FormMode.READ_ONLY, currentOdometerKm = vehicle.odometerKm)
            }
        }
    }

    fun onCategory(c: LogCategory) = state.update { it.copy(category = c) }
    fun onTitle(v: String) = state.update { it.copy(title = v, errors = it.errors - Field.TITLE) }
    fun onDate(d: LocalDate) = state.update { it.copy(date = d, errors = it.errors - Field.DATE) }
    fun onOdometer(v: String) = state.update { it.copy(odometerText = v.filter { c -> c.isDigit() || c == ',' }, errors = it.errors - Field.ODOMETER) }
    fun onAmount(v: String) = state.update { it.copy(amountText = v.filter { c -> c.isDigit() || c == '.' || c == ',' }, errors = it.errors - Field.AMOUNT) }
    fun onVendor(v: String) = state.update { it.copy(vendor = v, errors = it.errors - Field.VENDOR) }
    fun onNotes(v: String) = state.update { it.copy(notes = v, errors = it.errors - Field.NOTES) }

    fun save() {
        val s = state.value
        if (s.isSaving || s.mode == FormMode.READ_ONLY) return
        val amount = if (s.amountText.isBlank()) 0L else Money.parseToPaise(s.amountText)
        val odometer = if (s.odometerText.isBlank()) null else Odometer.parse(s.odometerText)
        val errors = buildMap {
            if (amount == null) put(Field.AMOUNT, "Enter a valid amount")
            if (s.odometerText.isNotBlank() && odometer == null) put(Field.ODOMETER, "Enter a reading up to 20,00,000 km")
        }
        if (errors.isNotEmpty()) { state.update { it.copy(errors = it.errors + errors) }; return }
        state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val draft = LogDraft(s.category, s.title, s.date, odometer, amount!!, s.vendor, s.notes)
            val result = saveLog(route.vehicleId, draft, existing)
            state.update { it.copy(isSaving = false) }
            result.onSuccess {
                if (it == WriteOutcome.QUEUED) snackbar.show(OFFLINE_SAVED_MESSAGE)
                effectChannel.send(FormEffect.Close)
            }.onFailure { e ->
                if (e is DomainException.Validation) state.update { st -> st.copy(errors = e.errors.associate { it.field to it.message }) }
                else snackbar.show(e.message ?: "Couldn't save")
            }
        }
    }

    fun delete() {
        val entry = existing ?: return
        viewModelScope.launch {
            deleteEntry.log(route.vehicleId, entry.id)
                .onSuccess { snackbar.show("Log deleted"); effectChannel.send(FormEffect.Close) }
                .onFailure { snackbar.show(it.message ?: "Couldn't delete") }
        }
    }
}
