package com.vehiclemanager.app.ui.vehicle.documents

import com.vehiclemanager.app.navigation.RouteArgs
import com.vehiclemanager.app.navigation.optionalArg
import com.vehiclemanager.app.navigation.requireArg
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vehiclemanager.app.ui.TestTags
import com.vehiclemanager.app.ui.components.IconBadge
import com.vehiclemanager.app.ui.components.LoadingState
import com.vehiclemanager.app.ui.components.PendingSyncIcon
import com.vehiclemanager.app.ui.components.Pill
import com.vehiclemanager.app.ui.components.VmCard
import com.vehiclemanager.app.ui.format.UiFormat
import com.vehiclemanager.app.ui.format.icon
import com.vehiclemanager.app.ui.format.label
import com.vehiclemanager.app.ui.format.statusColor
import com.vehiclemanager.domain.logic.ComplianceEvaluator
import com.vehiclemanager.domain.logic.DocStatusItem
import com.vehiclemanager.domain.logic.Permissions
import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.FuelType
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.ComplianceRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import com.vehiclemanager.domain.util.Clock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class DocumentsUiState(
    val isLoading: Boolean = true,
    val items: List<DocStatusItem> = emptyList(),
    val isElectric: Boolean = false,
    val canAdd: Boolean = false,
)

@HiltViewModel
class DocumentsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    vehicles: VehicleRepository,
    compliance: ComplianceRepository,
    auth: AuthRepository,
    clock: Clock,
) : ViewModel() {
    private val vehicleId = savedStateHandle.requireArg(RouteArgs.VEHICLE_ID)

    val uiState: StateFlow<DocumentsUiState> = combine(
        vehicles.observeVehicle(vehicleId).filterNotNull(),
        compliance.observeRecords(vehicleId),
        auth.currentUser,
    ) { v, records, user ->
        DocumentsUiState(
            isLoading = false,
            items = ComplianceEvaluator.summarize(v.fuelType, records, clock.today()).items,
            isElectric = v.fuelType == FuelType.ELECTRIC,
            canAdd = Permissions.canAddEntries(user?.uid?.let(v::roleOf)),
        )
    }.catch { emit(DocumentsUiState(isLoading = false)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DocumentsUiState())
}

@Composable
fun DocumentsTab(onAdd: (DocType) -> Unit, onOpen: (String) -> Unit, vm: DocumentsViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    if (state.isLoading) { LoadingState(); return }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(state.items, key = { it.docType }) { item -> DocumentCard(item, state.canAdd, onAdd, onOpen) }
        if (state.isElectric) {
            item {
                Text("PUCC isn't needed for electric vehicles.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun DocumentCard(item: DocStatusItem, canAdd: Boolean, onAdd: (DocType) -> Unit, onOpen: (String) -> Unit) {
    var showHistory by rememberSaveable(item.docType) { mutableStateOf(false) }
    val current = item.current
    val color = item.status.statusColor()
    VmCard(Modifier.testTag(TestTags.docCard(item.docType)), onClick = current?.let { { onOpen(it.id) } }) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBadge(item.docType.icon(), color)
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(item.docType.label(), style = MaterialTheme.typography.titleMedium)
                    if (current?.hasPendingWrites == true) PendingSyncIcon()
                    Spacer(Modifier.weight(1f))
                    Pill(item.status.label(), color)
                }
                Spacer(Modifier.height(4.dp))
                if (current == null) {
                    Text("No record yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(
                        buildAnnotatedString {
                            append("Valid until ${UiFormat.date(current.validUntil)} · ")
                            withStyle(SpanStyle(color = color)) { append(UiFormat.relativeExpiry(item.daysLeft ?: 0)) }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    val details = listOf(current.referenceNo.takeIf { it.isNotBlank() }?.let { "Ref $it" }, current.provider.takeIf { it.isNotBlank() })
                        .filterNotNull()
                    if (details.isNotEmpty()) {
                        Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(Modifier.padding(top = 4.dp)) {
                    if (canAdd) {
                        TextButton(onClick = { onAdd(item.docType) }, modifier = Modifier.testTag(TestTags.docAction(item.docType))) {
                            Text(if (current == null) "Add" else "Renew")
                        }
                    }
                    if (item.history.isNotEmpty()) {
                        TextButton(onClick = { showHistory = !showHistory }, modifier = Modifier.testTag(TestTags.docHistory(item.docType))) {
                            Text(if (showHistory) "Hide history" else "History (${item.history.size})")
                        }
                    }
                }
                if (showHistory) {
                    item.history.forEach { r ->
                        Text(
                            listOfNotNull(
                                listOfNotNull(r.validFrom?.let(UiFormat::date), UiFormat.date(r.validUntil)).joinToString(" – "),
                                r.referenceNo.takeIf { it.isNotBlank() }?.let { "Ref $it" },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().clickable { onOpen(r.id) }.padding(vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}
