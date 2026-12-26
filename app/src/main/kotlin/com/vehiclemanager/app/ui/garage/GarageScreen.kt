package com.vehiclemanager.app.ui.garage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AddCircle
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vehiclemanager.app.ui.TestTags
import com.vehiclemanager.app.ui.components.EmptyState
import com.vehiclemanager.app.ui.components.ErrorState
import com.vehiclemanager.app.ui.components.LoadingState
import com.vehiclemanager.app.ui.components.OfflineBanner
import com.vehiclemanager.app.ui.components.PendingSyncIcon
import com.vehiclemanager.app.ui.components.Pill
import com.vehiclemanager.app.ui.components.SectionHeader
import com.vehiclemanager.app.ui.components.StateAction
import com.vehiclemanager.app.ui.components.StatusDot
import com.vehiclemanager.app.ui.components.VmCard
import com.vehiclemanager.app.ui.components.VmTopBar
import com.vehiclemanager.app.ui.format.UiFormat
import com.vehiclemanager.app.ui.format.color
import com.vehiclemanager.app.ui.format.icon
import com.vehiclemanager.app.ui.format.label
import com.vehiclemanager.app.ui.format.statusColor
import com.vehiclemanager.app.ui.theme.NumberStyle
import com.vehiclemanager.domain.logic.Odometer
import com.vehiclemanager.domain.model.Role
import com.vehiclemanager.domain.model.VehicleStatus
import com.vehiclemanager.domain.usecase.AttentionItem
import com.vehiclemanager.domain.usecase.VehicleCardData

@Composable
fun GarageRoute(
    onOpenVehicle: (String, Int) -> Unit,
    onAddVehicle: () -> Unit,
    onJoin: () -> Unit,
    onOpenSpend: () -> Unit,
    onOpenSettings: () -> Unit,
    vm: GarageViewModel = hiltViewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    GarageScreen(state, onOpenVehicle, onAddVehicle, onJoin, onOpenSpend, onOpenSettings, vm::setFilter, vm::retry)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GarageScreen(
    state: GarageUiState,
    onOpenVehicle: (String, Int) -> Unit,
    onAddVehicle: () -> Unit,
    onJoin: () -> Unit,
    onOpenSpend: () -> Unit,
    onOpenSettings: () -> Unit,
    onFilter: (GarageFilter) -> Unit,
    onRetry: () -> Unit,
) {
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            VmTopBar("Garage") {
                IconButton(onClick = onOpenSpend, modifier = Modifier.testTag(TestTags.GARAGE_SPEND)) {
                    Icon(Icons.Outlined.BarChart, contentDescription = "Spending")
                }
                IconButton(onClick = onOpenSettings, modifier = Modifier.testTag(TestTags.GARAGE_SETTINGS)) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                }
            }
        },
        floatingActionButton = {
            if (state is GarageUiState.Content && !state.isEmpty) {
                ExtendedFloatingActionButton(
                    onClick = { showAddSheet = true },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("Add") },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.navigationBarsPadding().testTag(TestTags.GARAGE_FAB),
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OfflineBanner()
            when (state) {
                GarageUiState.Loading -> LoadingState()
                is GarageUiState.Error -> ErrorState(state.message, onRetry)
                is GarageUiState.Content ->
                    if (state.isEmpty) {
                        EmptyState(
                            icon = Icons.Outlined.DirectionsCar,
                            title = "Your garage is empty",
                            message = "Add your first vehicle, or join a family member's vehicle with an invite code.",
                            modifier = Modifier.testTag(TestTags.GARAGE_EMPTY),
                            primary = StateAction("Add vehicle", TestTags.GARAGE_EMPTY_ADD, onAddVehicle),
                            secondary = StateAction("Join with code", TestTags.GARAGE_EMPTY_JOIN, onJoin),
                        )
                    } else {
                        GarageContent(state, onOpenVehicle, onFilter)
                    }
            }
        }
    }
    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.padding(bottom = 32.dp)) {
                SheetRow(Icons.Outlined.AddCircle, "Add a vehicle", "Create it and invite your family", TestTags.GARAGE_ADD_VEHICLE) {
                    showAddSheet = false; onAddVehicle()
                }
                SheetRow(Icons.Outlined.GroupAdd, "Join with a code", "Enter a 6-character invite code", TestTags.GARAGE_JOIN) {
                    showAddSheet = false; onJoin()
                }
            }
        }
    }
}

@Composable
private fun GarageContent(state: GarageUiState.Content, onOpenVehicle: (String, Int) -> Unit, onFilter: (GarageFilter) -> Unit) {
    var showAllAttention by rememberSaveable { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize().testTag(TestTags.GARAGE_LIST),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
    ) {
        if (state.attention.isNotEmpty() && state.filter == GarageFilter.ACTIVE) {
            item { SectionHeader("Needs attention", Modifier.padding(top = 0.dp), trailing = "${state.attention.size}") }
            item {
                VmCard(Modifier.testTag(TestTags.GARAGE_ATTENTION), contentPadding = 0.dp) {
                    val shown = if (showAllAttention) state.attention else state.attention.take(3)
                    shown.forEachIndexed { i, item ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        AttentionRow(item) { onOpenVehicle(item.vehicleId, 0) }
                    }
                    if (state.attention.size > 3) {
                        TextButton(onClick = { showAllAttention = !showAllAttention }, modifier = Modifier.padding(horizontal = 4.dp)) {
                            Text(if (showAllAttention) "Show less" else "Show all (${state.attention.size})")
                        }
                    }
                }
            }
        }
        item {
            Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterOption("Active (${state.activeCount})", state.filter == GarageFilter.ACTIVE, TestTags.GARAGE_FILTER_ACTIVE) { onFilter(GarageFilter.ACTIVE) }
                FilterOption("Archived (${state.archivedCount})", state.filter == GarageFilter.ARCHIVED, TestTags.GARAGE_FILTER_ARCHIVED) { onFilter(GarageFilter.ARCHIVED) }
            }
        }
        if (state.cards.isEmpty()) {
            item {
                Text(
                    if (state.filter == GarageFilter.ARCHIVED) "No archived vehicles" else "No active vehicles",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(state.cards, key = { it.vehicle.id }) { card ->
            VehicleCard(card, Modifier.padding(bottom = 12.dp)) { onOpenVehicle(card.vehicle.id, 0) }
        }
    }
}

@Composable
private fun FilterOption(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier.testTag(tag),
    )
}

@Composable
private fun AttentionRow(item: AttentionItem, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatusDot(item.status.statusColor())
        Column(Modifier.weight(1f)) {
            Text("${item.docType.label()} · ${item.vehicleName}", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.regNumber, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(UiFormat.relativeExpiry(item.daysLeft), style = MaterialTheme.typography.labelMedium, color = item.status.statusColor())
    }
}

@Composable
fun VehicleCard(card: VehicleCardData, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val v = card.vehicle
    VmCard(modifier.testTag(TestTags.vehicleCard(v.regNumber)), onClick = onClick) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier.size(44.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) { Icon(v.category.icon(), contentDescription = v.category.label(), tint = MaterialTheme.colorScheme.primary) }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(v.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (v.hasPendingWrites) PendingSyncIcon()
                    Spacer(Modifier.weight(1f))
                    if (v.status != VehicleStatus.ACTIVE) Pill(v.status.label(), v.status.color())
                }
                Text(v.regNumber, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(2.dp))
                Text(
                    "${Odometer.format(v.odometerKm)} · ${v.fuelType.label()}",
                    style = MaterialTheme.typography.bodySmall.merge(NumberStyle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val h = card.health
                    StatusDot(h.worst.statusColor())
                    Text(
                        when {
                            h.expiredCount > 0 -> "${h.expiredCount} expired"
                            h.expiringCount > 0 -> "${h.expiringCount} expiring"
                            h.worst != null -> "All valid"
                            else -> "No documents"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = h.worst.statusColor(),
                    )
                    Spacer(Modifier.weight(1f))
                    card.myRole?.takeIf { it != Role.OWNER }?.let { Pill(it.label(), it.color()) }
                }
            }
        }
    }
}

@Composable
private fun SheetRow(icon: ImageVector, title: String, subtitle: String, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
