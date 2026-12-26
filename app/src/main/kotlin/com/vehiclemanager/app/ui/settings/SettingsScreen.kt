package com.vehiclemanager.app.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vehiclemanager.app.BuildConfig
import com.vehiclemanager.app.reminders.ReminderScheduler
import com.vehiclemanager.app.ui.TestTags
import com.vehiclemanager.app.ui.components.ConfirmDialog
import com.vehiclemanager.app.ui.components.InitialsAvatar
import com.vehiclemanager.app.ui.components.SectionHeader
import com.vehiclemanager.app.ui.components.VmCard
import com.vehiclemanager.app.ui.components.VmTopBar

@Composable
fun SettingsRoute(onBack: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var notificationsAllowed by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    LifecycleResumeEffect(Unit) {
        notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose {}
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsAllowed = granted
        vm.setReminders(granted)
    }
    SettingsScreen(
        state = state,
        notificationsAllowed = notificationsAllowed,
        onBack = onBack,
        onReminders = { enabled ->
            val needsPermission = Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (enabled && needsPermission) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else vm.setReminders(enabled)
        },
        onOpenNotificationSettings = {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
            )
        },
        onRunReminders = { ReminderScheduler.runNow(context) },
        onLoadSampleData = vm::loadSampleData,
        onSignOut = vm::signOut,
    )
}

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    notificationsAllowed: Boolean,
    onBack: () -> Unit,
    onReminders: (Boolean) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onRunReminders: () -> Unit,
    onLoadSampleData: () -> Unit,
    onSignOut: () -> Unit,
) {
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = { VmTopBar("Settings", onBack = onBack) }, containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding(),
        ) {
            SectionHeader("Account", Modifier.padding(top = 0.dp))
            VmCard(Modifier.testTag(TestTags.SETTINGS_ACCOUNT)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    InitialsAvatar(state.user?.displayName ?: "?", size = 40.dp)
                    Column {
                        Text(state.user?.displayName ?: "", style = MaterialTheme.typography.titleMedium)
                        state.user?.email?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            SectionHeader("Reminders")
            VmCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Expiry reminders", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Notify 30, 7 and 1 day before a document expires, and on the day.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.remindersEnabled && notificationsAllowed,
                        onCheckedChange = onReminders,
                        modifier = Modifier.testTag(TestTags.SETTINGS_REMINDERS),
                    )
                }
                if (!notificationsAllowed) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.testTag(TestTags.SETTINGS_NOTIF_BLOCKED), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Notifications are blocked for this app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onOpenNotificationSettings) { Text("Open settings") }
                    }
                }
                if (BuildConfig.DEBUG) {
                    TextButton(onClick = onRunReminders, modifier = Modifier.testTag(TestTags.SETTINGS_RUN_REMINDERS)) {
                        Text("Run reminder check now")
                    }
                }
            }

            if (state.sampleDataAvailable) {
                SectionHeader("Testing")
                VmCard {
                    Text("Emulator build", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Loads sample vehicles, documents and logs for Test User A, and adds Test User B to one vehicle.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = onLoadSampleData,
                        enabled = !state.isLoadingSample,
                        modifier = Modifier.testTag(TestTags.SETTINGS_SAMPLE_DATA),
                    ) { Text(if (state.isLoadingSample) "Loading…" else "Load sample data") }
                }
            }

            SectionHeader("About")
            VmCard {
                Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge)
                if (BuildConfig.USE_EMULATOR) {
                    Text("Connected to Firebase emulators", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(24.dp))
            OutlinedButton(
                onClick = { confirmSignOut = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag(TestTags.SETTINGS_SIGN_OUT),
            ) { Text("Sign out") }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (confirmSignOut) {
        ConfirmDialog(
            title = "Sign out?",
            message = "Your data stays safe in the cloud.",
            confirmLabel = "Sign out",
            onConfirm = onSignOut,
            onDismiss = { confirmSignOut = false },
        )
    }
}
