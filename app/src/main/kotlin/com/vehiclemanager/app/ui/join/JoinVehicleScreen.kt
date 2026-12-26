package com.vehiclemanager.app.ui.join

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vehiclemanager.app.ui.TestTags
import com.vehiclemanager.app.ui.components.LocalIsOnline
import com.vehiclemanager.app.ui.components.OfflineBanner
import com.vehiclemanager.app.ui.components.VmTextField
import com.vehiclemanager.app.ui.components.VmTopBar
import com.vehiclemanager.domain.logic.InviteCode
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.usecase.JoinVehicleUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class JoinUiState(val code: String = "", val isJoining: Boolean = false, val error: String? = null) {
    val canSubmit: Boolean get() = InviteCode.isValid(code) && !isJoining
}

sealed interface JoinEffect { data class Joined(val vehicleId: String) : JoinEffect }

@HiltViewModel
class JoinVehicleViewModel @Inject constructor(private val join: JoinVehicleUseCase) : ViewModel() {
    private val state = MutableStateFlow(JoinUiState())
    val uiState: StateFlow<JoinUiState> = state.asStateFlow()
    private val effectChannel = Channel<JoinEffect>(Channel.BUFFERED)
    val effects: Flow<JoinEffect> = effectChannel.receiveAsFlow()

    /** Uppercases and keeps only characters that can appear in a code. */
    fun onCodeChange(raw: String) = state.update {
        it.copy(code = raw.uppercase().filter { c -> c in InviteCode.ALPHABET }.take(InviteCode.LENGTH), error = null)
    }

    fun join() {
        if (!state.value.canSubmit) return
        state.update { it.copy(isJoining = true, error = null) }
        viewModelScope.launch {
            join(state.value.code)
                .onSuccess { state.update { s -> s.copy(isJoining = false) }; effectChannel.send(JoinEffect.Joined(it)) }
                .onFailure { e ->
                    val message = when (e) {
                        DomainException.InvalidInviteCode -> "No vehicle found for this code"
                        DomainException.NetworkRequired -> "You need to be online to join"
                        else -> e.message ?: "Couldn't join"
                    }
                    state.update { it.copy(isJoining = false, error = message) }
                }
        }
    }
}

@Composable
fun JoinVehicleRoute(onBack: () -> Unit, onJoined: (String) -> Unit, vm: JoinVehicleViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.effects.collect { if (it is JoinEffect.Joined) onJoined(it.vehicleId) } }
    val online = LocalIsOnline.current
    Scaffold(topBar = { VmTopBar("Join a vehicle", onBack = onBack) }, containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OfflineBanner()
            Column(Modifier.padding(24.dp)) {
                Text(
                    "Ask the owner for the 6-character invite code. You'll join as a contributor.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))
                VmTextField(
                    value = state.code,
                    onValueChange = vm::onCodeChange,
                    label = "Invite code",
                    error = state.error,
                    capitalization = KeyboardCapitalization.Characters,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done,
                    onDone = vm::join,
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 28.sp,
                        letterSpacing = 8.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface),
                    tag = TestTags.JOIN_CODE,
                )
                if (state.error != null) Spacer(Modifier.height(0.dp).testTag(TestTags.JOIN_ERROR))
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = vm::join,
                    enabled = state.canSubmit && online,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag(TestTags.JOIN_SUBMIT),
                ) {
                    if (state.isJoining) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Join")
                }
            }
        }
    }
}
