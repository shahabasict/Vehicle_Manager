package com.vehiclemanager.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.vehiclemanager.data.firestore.toDomain
import com.vehiclemanager.domain.model.AppUser
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

@Singleton
class FirebaseAuthRepository @Inject constructor(private val auth: FirebaseAuth) : AuthRepository {
    private val user = MutableStateFlow(auth.currentUser?.toAppUser())
    override val currentUser: StateFlow<AppUser?> = user.asStateFlow()

    init {
        auth.addAuthStateListener { user.value = it.currentUser?.toAppUser() }
    }

    /** Profile changes (display name) don't fire the auth listener, so callers can refresh by hand. */
    fun refreshUser() {
        user.value = auth.currentUser?.toAppUser()
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): AppUser = try {
        val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        (result.user ?: throw DomainException.NotSignedIn).toAppUser().also { user.value = it }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw e.toDomain()
    }

    override suspend fun signOut() {
        auth.signOut()
        user.value = null
    }
}

fun FirebaseUser.toAppUser() = AppUser(
    uid = uid,
    displayName = displayName?.takeIf { it.isNotBlank() } ?: email?.substringBefore('@') ?: "Member",
    email = email,
)
