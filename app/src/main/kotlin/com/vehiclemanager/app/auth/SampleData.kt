package com.vehiclemanager.app.auth

import com.vehiclemanager.data.emulator.SampleDataSeeder
import com.vehiclemanager.data.emulator.EmulatorAuth
import javax.inject.Inject

/** Emulator builds: loads realistic fake data. Behind an interface so ViewModels stay testable. */
interface SampleData {
    val available: Boolean
    suspend fun load()
}

class EmulatorSampleData @Inject constructor(
    private val emulatorAuth: EmulatorAuth,
    private val seeder: SampleDataSeeder,
) : SampleData {
    override val available: Boolean get() = emulatorAuth.enabled
    override suspend fun load() = seeder.seed()
}
