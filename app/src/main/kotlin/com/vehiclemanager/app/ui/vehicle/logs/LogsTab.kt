package com.vehiclemanager.app.ui.vehicle.logs

import com.vehiclemanager.app.navigation.RouteArgs
import com.vehiclemanager.app.navigation.optionalArg
import com.vehiclemanager.app.navigation.requireArg
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vehiclemanager.app.ui.TestTags
import com.vehiclemanager.app.ui.components.EmptyState
import com.vehiclemanager.app.ui.components.IconBadge
import com.vehiclemanager.app.ui.components.LoadingState
import com.vehiclemanager.app.ui.components.PendingSyncIcon
import com.vehiclemanager.app.ui.components.StateAction
import com.vehiclemanager.app.ui.components.VmCard
import com.vehiclemanager.app.ui.format.UiFormat
import com.vehiclemanager.app.ui.format.icon
import com.vehiclemanager.app.ui.format.label
import com.vehiclemanager.app.ui.theme.NumberStyle
import com.vehiclemanager.domain.logic.Money
import com.vehiclemanager.domain.logic.Odometer
import com.vehiclemanager.domain.logic.Permissions
import com.vehiclemanager.domain.model.LogCategory
import com.vehiclemanager.domain.model.LogEntry
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.LogRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class LogsUiState(
    val isLoading: Boolean = true,
    val groups: List<MonthGroup> = emptyList(),
    val filter: LogCategory? = null,
    val canAdd: Boolean = false,
    val isEmpty: Boolean = true,
)

@HiltViewModel
class LogsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    vehicles: VehicleRepository,
    logs: LogRepository,
    auth: AuthRepository,
) : ViewModel() {
    private val vehicleId = savedStateHandle.requireArg(RouteArgs.VEHICLE_ID)
    private val filter = MutableStateFlow<LogCategory?>(null)

    val uiState: StateFlow<LogsUiState> = combine(
        vehicles.observeVehicle(vehicleId).filterNotNull(), logs.observeLogs(vehicleId), auth.currentUser, filter,
    ) { v, list, user, f ->
        LogsUiState(false, groupByMonth(list, f), f, Permissions.canAddEntries(user?.uid?.let(v::roleOf)), list.isEmpty())
    }.catch { emit(LogsUiState(isLoading = false)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LogsUiState())

    fun setFilter(c: LogCategory?) { filter.value = c }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LogsTab(onAdd: () -> Unit, onOpen: (String) -> Unit, vm: LogsViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    if (state.isLoading) { LoadingState(); return }
    if (state.isEmpty) {
        EmptyState(
            icon = Icons.AutoMirrored.Outlined.ReceiptLong,
            title = "No logs yet",
            message = "Add services, washes and other upkeep as you pay for them.",
            modifier = Modifier.testTag(TestTags.LOGS_EMPTY),
            primary = if (state.canAdd) StateAction("Add log", onClick = onAdd) else null,
        )
        return
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            (listOf<LogCategory?>(null) + LogCategory.entries).forEach { c ->
                FilterChip(
                    selected = state.filter == c,
                    onClick = { vm.setFilter(c) },
                    label = { Text(c?.label() ?: "All") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier.testTag(TestTags.logsFilter(c)),
                )
            }
        }
        if (state.groups.isEmpty()) {
            Text("No ${state.filter?.label()?.lowercase() ?: ""} logs", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
        }
        LazyColumn(
            Modifier.fillMaxSize().testTag(TestTags.LOGS_LIST),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        ) {
            state.groups.forEach { group ->
                stickyHeader(key = "h${group.month}") {
                    Row(
                        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(vertical = 8.dp),
                    ) {
                        Text(UiFormat.monthYear(group.month), style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text(Money.format(group.totalPaise), style = MaterialTheme.typography.labelLarge.merge(NumberStyle),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item(key = "c${group.month}") {
                    VmCard(Modifier.padding(bottom = 8.dp), contentPadding = 0.dp) {
                        group.logs.forEachIndexed { i, log ->
                            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            LogRow(log) { onOpen(log.id) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogRow(log: LogEntry, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp).testTag(TestTags.logRow(log.title)),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        IconBadge(log.category.icon(), MaterialTheme.colorScheme.primary, size = 36.dp)
        Column(Modifier.weight(1f)) {
            Text(log.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(UiFormat.shortDate(log.performedAt), log.odometerKm?.let(Odometer::format), log.vendor.takeIf { it.isNotBlank() })
                    .joinToString(" · "),
                style = MaterialTheme.typography.bodySmall.merge(NumberStyle),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("by ${log.loggedByName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (log.hasPendingWrites) PendingSyncIcon()
            }
        }
        Text(
            if (log.costPaise == 0L) "—" else Money.format(log.costPaise),
            style = MaterialTheme.typography.titleMedium.merge(NumberStyle),
        )
    }
}
