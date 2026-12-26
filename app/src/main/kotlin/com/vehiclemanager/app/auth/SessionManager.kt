package com.vehiclemanager.app.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.vehiclemanager.data.emulator.EmulatorAuth
import com.vehiclemanager.domain.repository.AuthRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

interface SignOutAction {
    suspend fun signOut()
}

class SessionManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val auth: AuthRepository,
) : SignOutAction {
    override suspend fun signOut() {
        auth.signOut()
        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
    }
}

/** Emulator builds sign in fake test users; behind an interface so ViewModel tests can fake it. */
interface TestSignIn {
    val enabled: Boolean
    suspend fun signIn(key: String)
}

class EmulatorTestSignIn @Inject constructor(private val emulatorAuth: EmulatorAuth) : TestSignIn {
    override val enabled: Boolean get() = emulatorAuth.enabled
    override suspend fun signIn(key: String) = emulatorAuth.signInTestUser(key)
}
