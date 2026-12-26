package com.vehiclemanager.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val VmDarkColors = darkColorScheme(
    background = Color(0xFF0E1013),
    onBackground = Color(0xFFE6E8EB),
    surface = Color(0xFF16191E),
    onSurface = Color(0xFFE6E8EB),
    surfaceVariant = Color(0xFF1E2228),
    onSurfaceVariant = Color(0xFF9AA3AE),
    surfaceContainerLowest = Color(0xFF0B0D10),
    surfaceContainerLow = Color(0xFF14171B),
    surfaceContainer = Color(0xFF1A1E24),
    surfaceContainerHigh = Color(0xFF1E2228),
    surfaceContainerHighest = Color(0xFF252A31),
    surfaceTint = Color(0xFF16191E),
    outline = Color(0xFF2A2F37),
    outlineVariant = Color(0xFF22262D),
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF04201C),
    primaryContainer = Color(0xFF123B37),
    onPrimaryContainer = Color(0xFFA7F3EA),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF0E1013),
    secondaryContainer = Color(0xFF232A33),
    onSecondaryContainer = Color(0xFFCBD5E1),
    error = Color(0xFFF87171),
    onError = Color(0xFF2A0A0A),
    errorContainer = Color(0xFF3B1518),
    onErrorContainer = Color(0xFFFECACA),
    scrim = Color(0xFF000000),
)

/** Status colors that Material's scheme doesn't have. */
@Immutable
data class VmColors(
    val valid: Color = Color(0xFF34D399),
    val expiringSoon: Color = Color(0xFFFBBF24),
    val expired: Color = Color(0xFFF87171),
    val notAdded: Color = Color(0xFF6B7280),
    val workshop: Color = Color(0xFFFBBF24),
    val parked: Color = Color(0xFF94A3B8),
    val archived: Color = Color(0xFF6B7280),
    val pending: Color = Color(0xFF9AA3AE),
)

val LocalVmColors = staticCompositionLocalOf { VmColors() }
