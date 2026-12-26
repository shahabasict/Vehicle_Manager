package com.vehiclemanager.domain.repository

import com.vehiclemanager.domain.logic.ReminderBucket
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    /** Defaults to true. */
    val remindersEnabled: Flow<Boolean>
    suspend fun setRemindersEnabled(enabled: Boolean)
    suspend fun lastNotifiedBucket(key: String): ReminderBucket?
    suspend fun setLastNotifiedBucket(key: String, bucket: ReminderBucket)
}
