package com.vehiclemanager.data.di

import com.vehiclemanager.data.repository.FirebaseAuthRepository
import com.vehiclemanager.data.repository.FirestoreComplianceRepository
import com.vehiclemanager.data.repository.FirestoreLogRepository
import com.vehiclemanager.data.repository.FirestoreVehicleRepository
import com.vehiclemanager.data.settings.DataStoreSettingsRepository
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.ComplianceRepository
import com.vehiclemanager.domain.repository.LogRepository
import com.vehiclemanager.domain.repository.SettingsRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Binds the domain repository interfaces to their Firebase implementations. */
@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds @Singleton abstract fun auth(impl: FirebaseAuthRepository): AuthRepository
    @Binds @Singleton abstract fun vehicles(impl: FirestoreVehicleRepository): VehicleRepository
    @Binds @Singleton abstract fun compliance(impl: FirestoreComplianceRepository): ComplianceRepository
    @Binds @Singleton abstract fun logs(impl: FirestoreLogRepository): LogRepository
    @Binds @Singleton abstract fun settings(impl: DataStoreSettingsRepository): SettingsRepository
}
