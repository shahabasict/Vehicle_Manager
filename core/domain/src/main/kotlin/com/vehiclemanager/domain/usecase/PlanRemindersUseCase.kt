package com.vehiclemanager.domain.usecase

import com.vehiclemanager.domain.logic.Reminder
import com.vehiclemanager.domain.logic.ReminderPlanner
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.ComplianceRepository
import com.vehiclemanager.domain.repository.SettingsRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import com.vehiclemanager.domain.util.Clock
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Used by the daily background check: which expiry reminders are due now. */
class PlanRemindersUseCase @Inject constructor(
    private val auth: AuthRepository,
    private val vehicles: VehicleRepository,
    private val compliance: ComplianceRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(): List<Reminder> {
        if (auth.currentUser.value == null || !settings.remindersEnabled.first()) return emptyList()
        val list = vehicles.observeMyVehicles().first()
        val records = list.associate { it.id to compliance.observeRecords(it.id).first() }
        val lastNotified = records.values.flatten()
            .map(ReminderPlanner::keyFor)
            .associateWith { settings.lastNotifiedBucket(it) }
        return ReminderPlanner.plan(list, records, clock.today()) { lastNotified[it] }
    }

    suspend fun markNotified(reminder: Reminder) = settings.setLastNotifiedBucket(reminder.key, reminder.bucket)
}
