package com.vehiclemanager.app.ui.signin

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vehiclemanager.app.auth.TestSignIn
import com.vehiclemanager.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

data class SignInUiState(val isLoading: Boolean = false, val error: String? = null, val showTestUsers: Boolean = false)

/** No navigation here: AppRoot switches to the app as soon as the signed-in user changes. */
@HiltViewModel
class SignInViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val testSignIn: TestSignIn,
) : ViewModel() {
    private val state = MutableStateFlow(SignInUiState(showTestUsers = testSignIn.enabled))
    val uiState: StateFlow<SignInUiState> = state.asStateFlow()

    fun onGoogleStarted() = state.update { it.copy(isLoading = true, error = null) }

    fun onIdToken(token: String) = run { auth.signInWithGoogleIdToken(token) }

    fun onGoogleError(e: Throwable) {
        val message = when (e) {
            is GetCredentialCancellationException -> null
            is NoCredentialException -> "No Google account found on this phone. Add one in Settings → Accounts."
            else -> "Google sign-in failed. Please try again."
        }
        state.update { it.copy(isLoading = false, error = message) }
    }

    fun onTestUser(key: String) = run { testSignIn.signIn(key) }

    private fun run(block: suspend () -> Unit) {
        state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                block()
                state.update { it.copy(isLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.update { it.copy(isLoading = false, error = e.message ?: "Sign-in failed. Please try again.") }
            }
        }
    }
}
