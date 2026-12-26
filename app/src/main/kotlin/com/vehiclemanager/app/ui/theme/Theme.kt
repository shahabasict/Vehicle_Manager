package com.vehiclemanager.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/** Dark only, no wallpaper colors: the app always looks the same. */
@Composable
fun VehicleManagerTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalVmColors provides VmColors()) {
        MaterialTheme(colorScheme = VmDarkColors, typography = VmTypography, shapes = VmShapes, content = content)
    }
}

object VmTheme {
    val colors: VmColors
        @Composable get() = LocalVmColors.current
}
