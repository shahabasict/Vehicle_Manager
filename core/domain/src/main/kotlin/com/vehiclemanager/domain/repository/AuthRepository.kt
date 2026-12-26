package com.vehiclemanager.domain.repository

import com.vehiclemanager.domain.model.AppUser
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val currentUser: StateFlow<AppUser?>
    suspend fun signInWithGoogleIdToken(idToken: String): AppUser
    suspend fun signOut()
}
