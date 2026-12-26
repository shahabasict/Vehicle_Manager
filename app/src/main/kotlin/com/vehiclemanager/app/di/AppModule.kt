package com.vehiclemanager.app.di

import com.vehiclemanager.app.auth.EmulatorTestSignIn
import com.vehiclemanager.app.auth.SessionManager
import com.vehiclemanager.app.auth.SignOutAction
import com.vehiclemanager.app.auth.TestSignIn
import com.vehiclemanager.domain.util.Clock
import com.vehiclemanager.domain.util.DefaultClock
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {
    @Binds @Singleton abstract fun clock(impl: DefaultClock): Clock
    @Binds abstract fun signOut(impl: SessionManager): SignOutAction
    @Binds abstract fun testSignIn(impl: EmulatorTestSignIn): TestSignIn
    @Binds abstract fun sampleData(impl: com.vehiclemanager.app.auth.EmulatorSampleData): com.vehiclemanager.app.auth.SampleData

    companion object {
        @Provides
        @Singleton
        @ApplicationScope
        fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
