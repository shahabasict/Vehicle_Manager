package com.vehiclemanager.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.vehiclemanager.app.ui.AppRoot
import com.vehiclemanager.app.ui.theme.VehicleManagerTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    /** Vehicle to open, set when the app is launched from a reminder notification. */
    private val openVehicleId = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dark app: always light status/navigation bar icons, whatever the phone's theme.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        openVehicleId.value = intent.getStringExtra(EXTRA_VEHICLE_ID)
        setContent {
            VehicleManagerTheme {
                AppRoot(openVehicleId = openVehicleId, onVehicleOpened = { openVehicleId.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_VEHICLE_ID)?.let { openVehicleId.value = it }
    }

    companion object { const val EXTRA_VEHICLE_ID = "vehicleId" }
}
