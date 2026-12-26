package com.vehiclemanager.app.ui.vehicle

import com.vehiclemanager.app.ui.components.vmTag
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vehiclemanager.app.ui.TestTags
import com.vehiclemanager.app.ui.components.ConfirmDialog
import com.vehiclemanager.app.ui.components.LoadingState
import com.vehiclemanager.app.ui.components.OfflineBanner
import com.vehiclemanager.app.ui.components.Pill
import com.vehiclemanager.app.ui.components.VmCard
import com.vehiclemanager.app.ui.components.VmTopBar
import com.vehiclemanager.app.ui.format.color
import com.vehiclemanager.app.ui.format.label
import com.vehiclemanager.app.ui.theme.NumberStyle
import com.vehiclemanager.app.ui.vehicle.documents.DocumentsTab
import com.vehiclemanager.app.ui.vehicle.logs.LogsTab
import com.vehiclemanager.app.ui.vehicle.members.MembersTab
import com.vehiclemanager.app.ui.vehicle.spend.SpendTab
import com.vehiclemanager.domain.logic.Odometer
import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.VehicleStatus

private val TABS = listOf("Documents", "Logs", "Spend", "Members")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehicleDetailRoute(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onAddDocument: (String, DocType) -> Unit,
    onOpenDocument: (String, String) -> Unit,
    onAddLog: (String) -> Unit,
    onOpenLog: (String, String) -> Unit,
    vm: VehicleDetailViewModel = hiltViewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.effects.collect { if (it == VehicleDetailEffect.Close) onBack() } }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var statusSheet by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    val vehicle = state.vehicle

    Scaffold(
        topBar = {
            VmTopBar(vehicle?.name ?: "", onBack = onBack, titleTag = TestTags.VD_TITLE) {
                if (vehicle != null) {
                    if (state.canEdit) {
                        IconButton(onClick = { onEdit(vm.vehicleId) }, modifier = Modifier.vmTag(TestTags.VD_EDIT)) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit vehicle")
                        }
                    }
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.vmTag(TestTags.VD_MENU)) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        if (state.canEdit) {
                            DropdownMenuItem(text = { Text("Change status") }, onClick = { menuOpen = false; statusSheet = true },
                                modifier = Modifier.vmTag(TestTags.VD_MENU_STATUS))
                        }
                        DropdownMenuItem(text = { Text("Leave vehicle") }, onClick = { menuOpen = false; confirmLeave = true },
                            modifier = Modifier.vmTag(TestTags.VD_MENU_LEAVE))
                        if (state.canDelete) {
                            DropdownMenuItem(text = { Text("Delete vehicle", color = MaterialTheme.colorScheme.error) },
                                onClick = { menuOpen = false; confirmDelete = true }, modifier = Modifier.vmTag(TestTags.VD_MENU_DELETE))
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            if (vehicle != null && state.selectedTab == 1 && state.canAddEntries) {
                ExtendedFloatingActionButton(
                    onClick = { onAddLog(vm.vehicleId) },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("Add log") },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.navigationBarsPadding().vmTag(TestTags.LOGS_FAB),
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (vehicle == null) { LoadingState(Modifier.padding(padding)); return@Scaffold }
        Column(Modifier.fillMaxSize().padding(padding)) {
            OfflineBanner()
            Column(Modifier.padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(vehicle.regNumber, style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.sp))
                    Pill(vehicle.status.label(), vehicle.status.color())
                }
                Text(
                    listOfNotNull(vehicle.category.label(), vehicle.fuelType.label(), state.myRole?.let { "You're ${if (it.name == "OWNER") "an" else "a"} ${it.label().lowercase()}" })
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.vmTag(TestTags.VD_ROLE),
                )
                Spacer(Modifier.height(12.dp))
                VmCard(contentPadding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Odometer", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text(Odometer.format(vehicle.odometerKm), style = MaterialTheme.typography.titleLarge.merge(NumberStyle),
                            modifier = Modifier.vmTag(TestTags.VD_ODOMETER))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            PrimaryScrollableTabRow(selectedTabIndex = state.selectedTab, containerColor = MaterialTheme.colorScheme.background, edgePadding = 8.dp) {
                TABS.forEachIndexed { i, title ->
                    Tab(selected = state.selectedTab == i, onClick = { vm.selectTab(i) }, text = { Text(title, maxLines = 1) },
                        modifier = Modifier.vmTag(TestTags.vdTab(i)))
                }
            }
            Column(Modifier.weight(1f)) {
                when (state.selectedTab) {
                    0 -> DocumentsTab(onAdd = { onAddDocument(vm.vehicleId, it) }, onOpen = { onOpenDocument(vm.vehicleId, it) })
                    1 -> LogsTab(onAdd = { onAddLog(vm.vehicleId) }, onOpen = { onOpenLog(vm.vehicleId, it) })
                    2 -> SpendTab()
                    else -> MembersTab(onLeave = { confirmLeave = true })
                }
            }
        }
    }

    if (statusSheet && vehicle != null) {
        ModalBottomSheet(onDismissRequest = { statusSheet = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(bottom = 32.dp)) {
                Text("Change status", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
                VehicleStatus.entries.forEach { s ->
                    Row(
                        Modifier.fillMaxWidth().clickable { statusSheet = false; vm.setStatus(s) }
                            .padding(horizontal = 16.dp, vertical = 4.dp).vmTag(TestTags.statusOption(s)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = vehicle.status == s, onClick = { statusSheet = false; vm.setStatus(s) })
                        Text(s.label(), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
    if (confirmDelete && vehicle != null) {
        ConfirmDialog(
            title = "Delete ${vehicle.name}?",
            message = "This deletes the vehicle, all its documents and logs for every member. This can't be undone.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = vm::delete,
            onDismiss = { confirmDelete = false },
        )
    }
    if (confirmLeave && vehicle != null) {
        ConfirmDialog(
            title = "Leave ${vehicle.name}?",
            message = "You'll lose access until someone shares a code again.",
            confirmLabel = "Leave",
            destructive = true,
            onConfirm = vm::leave,
            onDismiss = { confirmLeave = false },
        )
    }
}
