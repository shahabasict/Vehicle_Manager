package com.vehiclemanager.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vehiclemanager.domain.logic.ReminderBucket
import com.vehiclemanager.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsStore by preferencesDataStore(name = "settings")

@Singleton
class DataStoreSettingsRepository @Inject constructor(@ApplicationContext context: Context) : SettingsRepository {
    private val store = context.settingsStore
    private val remindersKey = booleanPreferencesKey("reminders_enabled")
    private fun bucketKey(key: String) = stringPreferencesKey("reminder_$key")

    override val remindersEnabled: Flow<Boolean> = store.data.map { it[remindersKey] ?: true }

    override suspend fun setRemindersEnabled(enabled: Boolean) {
        store.edit { it[remindersKey] = enabled }
    }

    override suspend fun lastNotifiedBucket(key: String): ReminderBucket? =
        store.data.first()[bucketKey(key)]?.let { name -> ReminderBucket.entries.firstOrNull { it.name == name } }

    override suspend fun setLastNotifiedBucket(key: String, bucket: ReminderBucket) {
        store.edit { it[bucketKey(key)] = bucket.name }
    }
}
