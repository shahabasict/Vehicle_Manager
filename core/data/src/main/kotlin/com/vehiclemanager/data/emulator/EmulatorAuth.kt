package com.vehiclemanager.data.emulator

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.vehiclemanager.data.BuildConfig
import com.vehiclemanager.data.firestore.TAG
import com.vehiclemanager.data.repository.FirebaseAuthRepository
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/** Emulator builds only: signs in fake "Test User A/B" accounts without a real Google account. */
@Singleton
class EmulatorAuth @Inject constructor(
    private val auth: FirebaseAuth,
    private val repo: FirebaseAuthRepository,
) {
    val enabled: Boolean get() = BuildConfig.USE_EMULATOR

    /** [key] is "a" or "b". */
    suspend fun signInTestUser(key: String) {
        check(enabled) { "Emulator builds only" }
        val name = "Test User ${key.uppercase()}"
        val email = "test.$key@example.com"
        // The Auth emulator accepts an unsigned JSON "ID token" for the Google provider.
        val fakeGoogleToken = """{"sub":"test-$key","email":"$email","name":"$name","email_verified":true}"""
        try {
            auth.signInWithCredential(GoogleAuthProvider.getCredential(fakeGoogleToken, null)).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w(TAG, "Fake Google token rejected, using email/password", e)
            try {
                auth.signInWithEmailAndPassword(email, PASSWORD).await()
            } catch (_: Exception) {
                auth.createUserWithEmailAndPassword(email, PASSWORD).await()
            }
        }
        auth.currentUser?.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name).build())?.await()
        repo.refreshUser()
    }

    private companion object { const val PASSWORD = "test-password" }
}
