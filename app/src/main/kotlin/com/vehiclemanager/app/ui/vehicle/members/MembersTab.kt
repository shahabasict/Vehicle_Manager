package com.vehiclemanager.app.ui.vehicle.members

import com.vehiclemanager.app.navigation.RouteArgs
import com.vehiclemanager.app.navigation.optionalArg
import com.vehiclemanager.app.navigation.requireArg
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vehiclemanager.app.ui.OFFLINE_SAVED_MESSAGE
import com.vehiclemanager.app.ui.SnackbarController
import com.vehiclemanager.app.ui.TestTags
import com.vehiclemanager.app.ui.components.ConfirmDialog
import com.vehiclemanager.app.ui.components.InitialsAvatar
import com.vehiclemanager.app.ui.components.LoadingState
import com.vehiclemanager.app.ui.components.Pill
import com.vehiclemanager.app.ui.components.SectionHeader
import com.vehiclemanager.app.ui.components.VmCard
import com.vehiclemanager.app.ui.format.color
import com.vehiclemanager.app.ui.format.label
import com.vehiclemanager.domain.logic.Permissions
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.Member
import com.vehiclemanager.domain.model.Role
import com.vehiclemanager.domain.model.Vehicle
import com.vehiclemanager.domain.model.WriteOutcome
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import com.vehiclemanager.domain.usecase.ManageMembersUseCase
import com.vehiclemanager.domain.usecase.RegenerateInviteCodeUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MembersUiState(
    val isLoading: Boolean = true,
    val vehicle: Vehicle? = null,
    val myUid: String = "",
    val myRole: Role? = null,
    val isBusy: Boolean = false,
) {
    val members: List<Member> get() = vehicle?.members.orEmpty()
    val isOwner: Boolean get() = Permissions.canManageMembers(myRole)
    val inviteCode: String? get() = vehicle?.inviteCode?.takeIf { Permissions.canSeeInviteCode(myRole) }
}

@HiltViewModel
class MembersViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    vehicles: VehicleRepository,
    auth: AuthRepository,
    private val manage: ManageMembersUseCase,
    private val regenerateCode: RegenerateInviteCodeUseCase,
    private val snackbar: SnackbarController,
) : ViewModel() {
    private val vehicleId = savedStateHandle.requireArg(RouteArgs.VEHICLE_ID)
    private val busy = MutableStateFlow(false)

    val uiState: StateFlow<MembersUiState> = combine(vehicles.observeVehicle(vehicleId).filterNotNull(), auth.currentUser, busy) { v, user, b ->
        val uid = user?.uid.orEmpty()
        MembersUiState(false, v, uid, v.roleOf(uid), b)
    }.catch { emit(MembersUiState(isLoading = false)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MembersUiState())

    fun onCopied() = snackbar.show("Code copied")
    fun changeRole(uid: String, role: Role) = run { manage.changeRole(vehicleId, uid, role) }
    fun remove(uid: String) = run { manage.remove(vehicleId, uid) }

    fun regenerate() {
        if (busy.value) return
        busy.value = true
        viewModelScope.launch {
            regenerateCode(vehicleId)
                .onSuccess { snackbar.show("New code: $it. The old code no longer works.") }
                .onFailure {
                    snackbar.show(if (it is DomainException.NetworkRequired) "You need to be online to change the code" else it.message ?: "Couldn't change the code")
                }
            busy.value = false
        }
    }

    private fun run(block: suspend () -> Result<WriteOutcome>) {
        viewModelScope.launch {
            block()
                .onSuccess { if (it == WriteOutcome.QUEUED) snackbar.show(OFFLINE_SAVED_MESSAGE) }
                .onFailure { snackbar.show(it.message ?: "Something went wrong") }
        }
    }
}

@Composable
fun MembersTab(onLeave: () -> Unit, vm: MembersViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val vehicle = state.vehicle
    if (state.isLoading || vehicle == null) { LoadingState(); return }
    val context = LocalContext.current
    var confirmRegenerate by rememberSaveable { mutableStateOf(false) }
    var confirmRemove by rememberSaveable { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        state.inviteCode?.let { code ->
            Spacer(Modifier.height(16.dp))
            VmCard {
                Text("Invite code", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    code,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 28.sp,
                    letterSpacing = 6.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(vertical = 4.dp).testTag(TestTags.MEMBERS_INVITE_CODE),
                )
                Text(
                    "Family members enter this code in Add → Join with a code. They join as contributors.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(onClick = { copy(context, code); vm.onCopied() }, modifier = Modifier.testTag(TestTags.MEMBERS_COPY)) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); Text("Copy")
                    }
                    FilledTonalButton(onClick = { share(context, vehicle, code) }, modifier = Modifier.testTag(TestTags.MEMBERS_SHARE)) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); Text("Share")
                    }
                    TextButton(onClick = { confirmRegenerate = true }, enabled = !state.isBusy, modifier = Modifier.testTag(TestTags.MEMBERS_REGENERATE)) {
                        Text("New code")
                    }
                }
            }
        }

        SectionHeader("Members", trailing = "${state.members.size}")
        VmCard(contentPadding = 0.dp) {
            state.members.forEachIndexed { i, m ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                MemberRow(
                    member = m,
                    isMe = m.uid == state.myUid,
                    canManage = state.isOwner && m.uid != state.myUid,
                    onRole = { role -> vm.changeRole(m.uid, role) },
                    onRemove = { confirmRemove = m.uid },
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        listOf(
            "Owner: edit the vehicle, manage members, delete records.",
            "Contributor: add documents and logs, edit their own entries.",
            "Viewer: read only.",
        ).forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }

        Spacer(Modifier.height(24.dp))
        OutlinedButton(
            onClick = onLeave,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag(TestTags.MEMBERS_LEAVE),
        ) { Text("Leave vehicle") }
        Spacer(Modifier.height(32.dp))
    }

    if (confirmRegenerate) {
        ConfirmDialog(
            title = "Create a new code?",
            message = "The current code will stop working. People who already joined are not affected.",
            confirmLabel = "Create",
            onConfirm = vm::regenerate,
            onDismiss = { confirmRegenerate = false },
        )
    }
    confirmRemove?.let { uid ->
        val name = state.members.firstOrNull { it.uid == uid }?.name ?: "this member"
        ConfirmDialog(
            title = "Remove $name?",
            message = "They'll lose access to this vehicle. Their logs stay.",
            confirmLabel = "Remove",
            destructive = true,
            onConfirm = { vm.remove(uid) },
            onDismiss = { confirmRemove = null },
        )
    }
}

@Composable
private fun MemberRow(member: Member, isMe: Boolean, canManage: Boolean, onRole: (Role) -> Unit, onRemove: () -> Unit) {
    var menu by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp).testTag(TestTags.memberRow(member.name)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        InitialsAvatar(member.name)
        Text(member.name + if (isMe) " (you)" else "", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Pill(member.role.label(), member.role.color())
        if (canManage) {
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.testTag(TestTags.memberMenu(member.name))) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Manage ${member.name}")
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    listOf(
                        Triple(Role.OWNER, "Make owner", TestTags.MEMBERS_MAKE_OWNER),
                        Triple(Role.CONTRIBUTOR, "Make contributor", TestTags.MEMBERS_MAKE_CONTRIBUTOR),
                        Triple(Role.VIEWER, "Make viewer", TestTags.MEMBERS_MAKE_VIEWER),
                    ).filter { it.first != member.role }.forEach { (role, label, tag) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; onRole(role) }, modifier = Modifier.testTag(tag))
                    }
                    DropdownMenuItem(
                        text = { Text("Remove from vehicle", color = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; onRemove() },
                        modifier = Modifier.testTag(TestTags.MEMBERS_REMOVE),
                    )
                }
            }
        } else {
            Spacer(Modifier.size(12.dp))
        }
    }
}

private fun copy(context: Context, code: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Invite code", code))
}

private fun share(context: Context, vehicle: Vehicle, code: String) {
    val text = "Join my vehicle \"${vehicle.name}\" (${vehicle.regNumber}) on Vehicle Manager. " +
        "Open the app → Add → Join with a code → $code"
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, "Share invite code"))
}
