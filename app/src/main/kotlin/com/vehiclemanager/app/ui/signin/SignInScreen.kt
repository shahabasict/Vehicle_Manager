package com.vehiclemanager.app.ui.signin

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vehiclemanager.app.auth.GoogleSignInClient
import com.vehiclemanager.app.ui.TestTags
import com.vehiclemanager.app.ui.theme.VehicleManagerTheme
import kotlinx.coroutines.launch

@Composable
fun SignInRoute(vm: SignInViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val client = remember { GoogleSignInClient() }
    SignInScreen(
        state = state,
        onGoogle = {
            vm.onGoogleStarted()
            scope.launch { runCatching { client.getIdToken(context) }.fold(vm::onIdToken, vm::onGoogleError) }
        },
        onTestUser = vm::onTestUser,
    )
}

@Composable
fun SignInScreen(state: SignInUiState, onGoogle: () -> Unit, onTestUser: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.size(72.dp).clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.DirectionsCar, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text("Vehicle Manager", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "Your family's shared garage",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(32.dp))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Feature(Icons.Outlined.Shield, "Track insurance, PUCC, tax and fitness")
            Feature(Icons.Outlined.Build, "Log services, washes and repairs")
            Feature(Icons.Outlined.Group, "Share with family using a code")
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onGoogle,
            enabled = !state.isLoading,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag(TestTags.SIGNIN_GOOGLE),
        ) {
            if (state.isLoading) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text("Continue with Google", style = MaterialTheme.typography.labelLarge)
            }
        }
        state.error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag(TestTags.SIGNIN_ERROR))
        }
        if (state.showTestUsers) {
            Spacer(Modifier.height(20.dp))
            Text("Emulator test users", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { onTestUser("a") }, enabled = !state.isLoading, modifier = Modifier.weight(1f).testTag(TestTags.SIGNIN_TEST_A)) { Text("Test user A") }
                OutlinedButton(onClick = { onTestUser("b") }, enabled = !state.isLoading, modifier = Modifier.weight(1f).testTag(TestTags.SIGNIN_TEST_B)) { Text("Test user B") }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Text-only records · Free forever",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun Feature(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0E1013)
@Composable
private fun SignInPreview() = VehicleManagerTheme { SignInScreen(SignInUiState(showTestUsers = true), {}, {}) }
