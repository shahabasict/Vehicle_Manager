package com.vehiclemanager.app.ui.format

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.LocalCarWash
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.TireRepair
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.vehiclemanager.app.ui.theme.VmTheme
import com.vehiclemanager.domain.model.ComplianceStatus
import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.FuelType
import com.vehiclemanager.domain.model.LogCategory
import com.vehiclemanager.domain.model.Role
import com.vehiclemanager.domain.model.VehicleCategory
import com.vehiclemanager.domain.model.VehicleStatus

fun VehicleCategory.label() = when (this) { VehicleCategory.CAR -> "Car"; VehicleCategory.BIKE -> "Bike" }
fun VehicleCategory.icon(): ImageVector = when (this) {
    VehicleCategory.CAR -> Icons.Outlined.DirectionsCar
    VehicleCategory.BIKE -> Icons.Outlined.TwoWheeler
}

fun FuelType.label() = when (this) {
    FuelType.PETROL -> "Petrol"; FuelType.DIESEL -> "Diesel"; FuelType.CNG -> "CNG"; FuelType.ELECTRIC -> "Electric"
}

fun VehicleStatus.label() = when (this) {
    VehicleStatus.ACTIVE -> "Active"; VehicleStatus.IN_WORKSHOP -> "In workshop"
    VehicleStatus.PARKED -> "Parked"; VehicleStatus.ARCHIVED -> "Archived"
}

@Composable
fun VehicleStatus.color(): Color = when (this) {
    VehicleStatus.ACTIVE -> MaterialTheme.colorScheme.primary
    VehicleStatus.IN_WORKSHOP -> VmTheme.colors.workshop
    VehicleStatus.PARKED -> VmTheme.colors.parked
    VehicleStatus.ARCHIVED -> VmTheme.colors.archived
}

fun Role.label() = when (this) { Role.OWNER -> "Owner"; Role.CONTRIBUTOR -> "Contributor"; Role.VIEWER -> "Viewer" }

@Composable
fun Role.color(): Color = when (this) {
    Role.OWNER -> MaterialTheme.colorScheme.primary
    Role.CONTRIBUTOR -> MaterialTheme.colorScheme.secondary
    Role.VIEWER -> VmTheme.colors.notAdded
}

fun DocType.label() = when (this) {
    DocType.INSURANCE -> "Insurance"; DocType.PUCC -> "PUCC"; DocType.TAX -> "Road tax"; DocType.FITNESS -> "Fitness (FC)"
}
fun DocType.icon(): ImageVector = when (this) {
    DocType.INSURANCE -> Icons.Outlined.Shield
    DocType.PUCC -> Icons.Outlined.Air
    DocType.TAX -> Icons.Outlined.AccountBalance
    DocType.FITNESS -> Icons.Outlined.FactCheck
}

fun LogCategory.label() = when (this) {
    LogCategory.SERVICE -> "Service"; LogCategory.ALIGNMENT -> "Alignment"; LogCategory.WASH -> "Wash"; LogCategory.GENERAL -> "General"
}
fun LogCategory.icon(): ImageVector = when (this) {
    LogCategory.SERVICE -> Icons.Outlined.Build
    LogCategory.ALIGNMENT -> Icons.Outlined.TireRepair
    LogCategory.WASH -> Icons.Outlined.LocalCarWash
    LogCategory.GENERAL -> Icons.AutoMirrored.Outlined.ReceiptLong
}

fun ComplianceStatus?.label() = when (this) {
    ComplianceStatus.VALID -> "Valid"; ComplianceStatus.EXPIRING_SOON -> "Expiring soon"
    ComplianceStatus.EXPIRED -> "Expired"; null -> "Not added"
}

@Composable
fun ComplianceStatus?.statusColor(): Color = when (this) {
    ComplianceStatus.VALID -> VmTheme.colors.valid
    ComplianceStatus.EXPIRING_SOON -> VmTheme.colors.expiringSoon
    ComplianceStatus.EXPIRED -> VmTheme.colors.expired
    null -> VmTheme.colors.notAdded
}
