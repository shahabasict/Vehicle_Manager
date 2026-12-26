package com.vehiclemanager.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.vehiclemanager.app.ui.complianceform.ComplianceFormRoute
import com.vehiclemanager.app.ui.garage.GarageRoute
import com.vehiclemanager.app.ui.garagespend.GarageSpendRoute
import com.vehiclemanager.app.ui.join.JoinVehicleRoute
import com.vehiclemanager.app.ui.logform.LogFormRoute
import com.vehiclemanager.app.ui.settings.SettingsRoute
import com.vehiclemanager.app.ui.vehicle.VehicleDetailRoute
import com.vehiclemanager.app.ui.vehicleform.VehicleFormRoute

@Composable
fun MainNavHost(nav: NavHostController) {
    NavHost(navController = nav, startDestination = GarageRoute) {
        composable<GarageRoute> {
            GarageRoute(
                onOpenVehicle = { id, tab -> nav.navigate(VehicleDetailRoute(id, tab)) },
                onAddVehicle = { nav.navigate(VehicleFormRoute()) },
                onJoin = { nav.navigate(JoinVehicleRoute) },
                onOpenSpend = { nav.navigate(GarageSpendRoute) },
                onOpenSettings = { nav.navigate(SettingsRoute) },
            )
        }
        composable<VehicleFormRoute> {
            VehicleFormRoute(
                onBack = { nav.popBackStack() },
                onSaved = { id, created ->
                    if (created) nav.navigate(VehicleDetailRoute(id)) { popUpTo<VehicleFormRoute> { inclusive = true } }
                    else nav.popBackStack()
                },
            )
        }
        composable<VehicleDetailRoute> {
            VehicleDetailRoute(
                onBack = { nav.popBackStack() },
                onEdit = { nav.navigate(VehicleFormRoute(it)) },
                onAddDocument = { id, type -> nav.navigate(ComplianceFormRoute(id, docType = type.name)) },
                onOpenDocument = { id, recordId -> nav.navigate(ComplianceFormRoute(id, recordId = recordId)) },
                onAddLog = { nav.navigate(LogFormRoute(it)) },
                onOpenLog = { id, logId -> nav.navigate(LogFormRoute(id, logId)) },
            )
        }
        composable<ComplianceFormRoute> { ComplianceFormRoute(onBack = { nav.popBackStack() }) }
        composable<LogFormRoute> { LogFormRoute(onBack = { nav.popBackStack() }) }
        composable<JoinVehicleRoute> {
            JoinVehicleRoute(
                onBack = { nav.popBackStack() },
                onJoined = { id -> nav.navigate(VehicleDetailRoute(id)) { popUpTo<JoinVehicleRoute> { inclusive = true } } },
            )
        }
        composable<GarageSpendRoute> {
            GarageSpendRoute(onBack = { nav.popBackStack() }, onOpenVehicle = { nav.navigate(VehicleDetailRoute(it, tab = 2)) })
        }
        composable<SettingsRoute> { SettingsRoute(onBack = { nav.popBackStack() }) }
    }
}
