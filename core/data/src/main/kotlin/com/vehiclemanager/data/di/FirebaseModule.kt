package com.vehiclemanager.data.di

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.vehiclemanager.data.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Reaches the Firebase emulators on the development computer through `adb reverse` (or 10.0.2.2 forwarding). */
const val EMULATOR_HOST = "127.0.0.1"

/** The only place Firebase singletons are created. Emulator builds are wired here, before any other use. */
@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {
    @Provides
    @Singleton
    fun auth(): FirebaseAuth = FirebaseAuth.getInstance().apply {
        if (BuildConfig.USE_EMULATOR) useEmulator(EMULATOR_HOST, 9099)
    }

    @Provides
    @Singleton
    fun firestore(): FirebaseFirestore = FirebaseFirestore.getInstance().apply {
        firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(PersistentCacheSettings.newBuilder().setSizeBytes(100L * 1024 * 1024).build())
            .build()
        if (BuildConfig.USE_EMULATOR) useEmulator(EMULATOR_HOST, 8080)
    }
}
