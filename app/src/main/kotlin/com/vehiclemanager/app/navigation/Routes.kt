package com.vehiclemanager.app.navigation

import androidx.lifecycle.SavedStateHandle
import kotlinx.serialization.Serializable

@Serializable object GarageRoute

/** tab: 0 Documents, 1 Logs, 2 Spend, 3 Members. */
@Serializable data class VehicleDetailRoute(val vehicleId: String, val tab: Int = 0)

@Serializable data class VehicleFormRoute(val vehicleId: String? = null)

@Serializable data class ComplianceFormRoute(val vehicleId: String, val recordId: String? = null, val docType: String? = null)

@Serializable data class LogFormRoute(val vehicleId: String, val logId: String? = null)

@Serializable object JoinVehicleRoute

@Serializable object GarageSpendRoute

@Serializable object SettingsRoute

/**
 * Route arguments, read straight from the SavedStateHandle by property name. Navigation stores type-safe route
 * properties under their names; reading them directly also works in plain JVM unit tests, unlike toRoute().
 */
object RouteArgs {
    const val VEHICLE_ID = "vehicleId"
    const val TAB = "tab"
    const val RECORD_ID = "recordId"
    const val DOC_TYPE = "docType"
    const val LOG_ID = "logId"
}

fun SavedStateHandle.requireArg(key: String): String = checkNotNull(get<String>(key)) { "Missing route argument '$key'" }
fun SavedStateHandle.optionalArg(key: String): String? = get<String>(key)
