package com.vehiclemanager.app.ui.complianceform

import com.vehiclemanager.app.navigation.RouteArgs
import com.vehiclemanager.app.navigation.optionalArg
import com.vehiclemanager.app.navigation.requireArg
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vehiclemanager.app.navigation.ComplianceFormRoute
import com.vehiclemanager.app.ui.OFFLINE_SAVED_MESSAGE
import com.vehiclemanager.app.ui.SnackbarController
import com.vehiclemanager.app.ui.common.FormMode
import com.vehiclemanager.domain.logic.ComplianceEvaluator
import com.vehiclemanager.domain.logic.Permissions
import com.vehiclemanager.domain.model.ComplianceDraft
import com.vehiclemanager.domain.model.ComplianceRecord
import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.Field
import com.vehiclemanager.domain.model.WriteOutcome
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.ComplianceRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import com.vehiclemanager.domain.usecase.DeleteEntryUseCase
import com.vehiclemanager.domain.usecase.SaveComplianceRecordUseCase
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

data class ComplianceFormUiState(
    val isLoading: Boolean = true,
    val mode: FormMode = FormMode.CREATE,
    val docType: DocType = DocType.INSURANCE,
    val applicableTypes: List<DocType> = DocType.entries,
    val referenceNo: String = "",
    val provider: String = "",
    val validFrom: LocalDate? = null,
    val validUntil: LocalDate? = null,
    val notes: String = "",
    val createdByName: String = "",
    val canDelete: Boolean = false,
    val errors: Map<Field, String> = emptyMap(),
    val isSaving: Boolean = false,
)

sealed interface FormEffect { data object Close : FormEffect }

@HiltViewModel
class ComplianceFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val vehicles: VehicleRepository,
    private val compliance: ComplianceRepository,
    private val auth: AuthRepository,
    private val saveRecord: SaveComplianceRecordUseCase,
    private val deleteEntry: DeleteEntryUseCase,
    private val snackbar: SnackbarController,
    private val clock: Clock,
) : ViewModel() {
    private val route = ComplianceFormRoute(
        vehicleId = savedStateHandle.requireArg(RouteArgs.VEHICLE_ID),
        recordId = savedStateHandle.optionalArg(RouteArgs.RECORD_ID),
        docType = savedStateHandle.optionalArg(RouteArgs.DOC_TYPE),
    )
    private val state = MutableStateFlow(ComplianceFormUiState())
    val uiState: StateFlow<ComplianceFormUiState> = state.asStateFlow()
    private val effectChannel = Channel<FormEffect>(Channel.BUFFERED)
    val effects: Flow<FormEffect> = effectChannel.receiveAsFlow()
    private var existing: ComplianceRecord? = null

    init { viewModelScope.launch { load() } }

    private suspend fun load() {
        val vehicle = vehicles.observeVehicle(route.vehicleId).first() ?: run { effectChannel.send(FormEffect.Close); return }
        val uid = auth.currentUser.value?.uid.orEmpty()
        val role = vehicle.roleOf(uid)
        val records = compliance.observeRecords(route.vehicleId).first()
        val applicable = ComplianceEvaluator.applicableDocTypes(vehicle.fuelType)
        val record = route.recordId?.let { id -> records.firstOrNull { it.id == id } }
        existing = record
        if (record != null) {
            val mode = if (Permissions.canEditEntry(role, record.createdByUid, uid)) FormMode.EDIT else FormMode.READ_ONLY
            state.value = ComplianceFormUiState(
                isLoading = false, mode = mode, docType = record.docType, applicableTypes = applicable,
                referenceNo = record.referenceNo, provider = record.provider, validFrom = record.validFrom,
                validUntil = record.validUntil, notes = record.notes, createdByName = record.createdByName,
                canDelete = mode == FormMode.EDIT && Permissions.canDelete(role),
            )
            return
        }
        val type = route.docType?.let { name -> DocType.entries.firstOrNull { it.name == name } }?.takeIf { it in applicable } ?: applicable.first()
        val canAdd = Permissions.canAddEntries(role)
        if (!canAdd) snackbar.show("Viewers can't add documents")
        state.value = prefillRenewal(
            ComplianceFormUiState(isLoading = false, mode = if (canAdd) FormMode.CREATE else FormMode.READ_ONLY, docType = type, applicableTypes = applicable),
            records,
        )
    }

    /** Renewing: keep the provider; start the day after the current record ends (if that's soon). */
    private fun prefillRenewal(s: ComplianceFormUiState, records: List<ComplianceRecord>): ComplianceFormUiState {
        val current = ComplianceEvaluator.currentRecords(records)[s.docType] ?: return s
        val nextStart = current.validUntil.plusDays(1)
        return s.copy(provider = current.provider, validFrom = nextStart.takeIf { !it.isAfter(clock.today().plusDays(30)) })
    }

    fun onType(t: DocType) {
        if (state.value.mode != FormMode.CREATE) return
        viewModelScope.launch {
            val records = compliance.observeRecords(route.vehicleId).first()
            state.update { prefillRenewal(it.copy(docType = t, provider = "", validFrom = null, errors = it.errors - Field.DOC_TYPE), records) }
        }
    }
    fun onReference(v: String) = state.update { it.copy(referenceNo = v, errors = it.errors - Field.REFERENCE) }
    fun onProvider(v: String) = state.update { it.copy(provider = v, errors = it.errors - Field.PROVIDER) }
    fun onValidFrom(d: LocalDate) = state.update { it.copy(validFrom = d, errors = it.errors - Field.VALID_FROM) }
    fun onValidUntil(d: LocalDate) = state.update { it.copy(validUntil = d, errors = it.errors - Field.VALID_UNTIL - Field.VALID_FROM) }
    fun onNotes(v: String) = state.update { it.copy(notes = v, errors = it.errors - Field.NOTES) }

    /** Quick chips: validity of [months] starting at validFrom (or today), ending the day before. */
    fun plusMonths(months: Long) = state.update {
        it.copy(validUntil = (it.validFrom ?: clock.today()).plusMonths(months).minusDays(1), errors = it.errors - Field.VALID_UNTIL)
    }

    fun save() {
        val s = state.value
        if (s.isSaving || s.mode == FormMode.READ_ONLY) return
        state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val draft = ComplianceDraft(s.docType, s.referenceNo, s.provider, s.validFrom, s.validUntil, s.notes)
            val result = saveRecord(route.vehicleId, draft, existing)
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
        val record = existing ?: return
        viewModelScope.launch {
            deleteEntry.compliance(route.vehicleId, record.id)
                .onSuccess { snackbar.show("Document deleted"); effectChannel.send(FormEffect.Close) }
                .onFailure { snackbar.show(it.message ?: "Couldn't delete") }
        }
    }
}
