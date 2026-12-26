package com.vehiclemanager.app

import com.vehiclemanager.data.emulator.EmulatorAuth
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.ComplianceRepository
import com.vehiclemanager.domain.repository.LogRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Debug builds only: lets end-to-end tests reach the app's own singletons to arrange data. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface E2EEntryPoint {
    fun authRepository(): AuthRepository
    fun emulatorAuth(): EmulatorAuth
    fun vehicleRepository(): VehicleRepository
    fun complianceRepository(): ComplianceRepository
    fun logRepository(): LogRepository
}
