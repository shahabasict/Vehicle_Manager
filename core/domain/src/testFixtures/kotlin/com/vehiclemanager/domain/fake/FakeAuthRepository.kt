package com.vehiclemanager.domain.fake

import com.vehiclemanager.domain.model.AppUser
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FakeAuthRepository(initial: AppUser? = null) : AuthRepository {
    private val user = MutableStateFlow(initial)
    override val currentUser: StateFlow<AppUser?> = user
    var failWith: DomainException? = null

    fun setUser(u: AppUser?) { user.value = u }

    override suspend fun signInWithGoogleIdToken(idToken: String): AppUser {
        failWith?.let { throw it }
        return AppUser(uid = idToken, displayName = "User $idToken", email = null).also { user.value = it }
    }

    override suspend fun signOut() { user.value = null }
}
