package com.vehiclemanager.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.vehiclemanager.app.connectivity.ConnectivityObserver
import com.vehiclemanager.app.navigation.MainNavHost
import com.vehiclemanager.app.navigation.VehicleDetailRoute
import com.vehiclemanager.app.ui.components.LocalIsOnline
import com.vehiclemanager.app.ui.signin.SignInRoute
import com.vehiclemanager.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class AppRootViewModel @Inject constructor(
    auth: AuthRepository,
    connectivity: ConnectivityObserver,
    val snackbar: SnackbarController,
) : ViewModel() {
    val user = auth.currentUser
    val isOnline = connectivity.isOnline
}

/** Signed out → sign-in screen; signed in → the app. Switching users resets navigation. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AppRoot(openVehicleId: StateFlow<String?>, onVehicleOpened: () -> Unit, vm: AppRootViewModel = hiltViewModel()) {
    val user by vm.user.collectAsStateWithLifecycle()
    val online by vm.isOnline.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.snackbar.messages.collect {
            snackbarHost.currentSnackbarData?.dismiss()
            snackbarHost.showSnackbar(it)
        }
    }
    CompositionLocalProvider(LocalIsOnline provides online) {
        // Surface (not a plain Box) so text everywhere defaults to onBackground instead of black.
        Surface(
            Modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) { Box(Modifier.fillMaxSize()) {
            val current = user
            if (current == null) {
                SignInRoute()
            } else {
                key(current.uid) {
                    val navController = rememberNavController()
                    val pending by openVehicleId.collectAsStateWithLifecycle()
                    LaunchedEffect(pending) {
                        pending?.let { navController.navigate(VehicleDetailRoute(it)); onVehicleOpened() }
                    }
                    MainNavHost(navController)
                }
            }
            SnackbarHost(
                snackbarHost,
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(16.dp),
            ) {
                Snackbar(
                    it,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
            }
        } }
    }
}
