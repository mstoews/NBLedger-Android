package com.nobleledger.mobile.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.nobleledger.mobile.data.auth.AuthEvent
import com.nobleledger.mobile.data.auth.AuthEventBus
import com.nobleledger.mobile.data.auth.AuthStore
import com.nobleledger.mobile.ui.auth.BiometricLockScreen
import com.nobleledger.mobile.ui.auth.LoginScreen
import com.nobleledger.mobile.ui.main.MainScaffold
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

object Routes {
    const val LOGIN = "login"
    const val BIOMETRIC_LOCK = "biometric_lock"
    const val MAIN = "main"
}

@HiltViewModel
class RootViewModel @Inject constructor(
    private val authStore: AuthStore,
    private val authEvents: AuthEventBus,
) : ViewModel() {

    val session = authStore.session.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AuthStore.Session(),
    )

    val events = authEvents.events

    fun logout() {
        viewModelScope.launch { authStore.clear() }
    }
}

@Composable
fun NBLedgerNavHost(vm: RootViewModel = hiltViewModel()) {
    val nav = rememberNavController()
    val session by vm.session.collectAsState()
    val scope = rememberCoroutineScope()

    // Decide the start destination based on persisted state at first composition.
    val startDestination = when {
        !session.isLoggedIn -> Routes.LOGIN
        session.biometricEnabled -> Routes.BIOMETRIC_LOCK
        else -> Routes.MAIN
    }

    // React to auth events globally (401 refresh failures, session expiry).
    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            when (event) {
                AuthEvent.Unauthorized -> {
                    scope.launch { vm.logout() }
                    nav.navigate(Routes.LOGIN) {
                        popUpTo(0)
                    }
                }
                AuthEvent.SessionExpired -> {
                    nav.navigate(Routes.BIOMETRIC_LOCK) {
                        popUpTo(0)
                    }
                }
            }
        }
    }

    NavHost(
        navController = nav,
        startDestination = startDestination,
    ) {
        composable(Routes.LOGIN) {
            LoginScreen(
                onLoggedIn = {
                    nav.navigate(Routes.MAIN) { popUpTo(Routes.LOGIN) { inclusive = true } }
                }
            )
        }
        composable(Routes.BIOMETRIC_LOCK) {
            BiometricLockScreen(
                onUnlocked = {
                    nav.navigate(Routes.MAIN) { popUpTo(Routes.BIOMETRIC_LOCK) { inclusive = true } }
                },
                onFallbackToLogin = {
                    vm.logout()
                    nav.navigate(Routes.LOGIN) { popUpTo(0) }
                },
            )
        }
        composable(Routes.MAIN) {
            MainScaffold(
                onLogout = {
                    vm.logout()
                    nav.navigate(Routes.LOGIN) { popUpTo(0) }
                },
            )
        }
    }
}

// Convenience so screens outside this file can request navigation without
// depending on Routes constants directly.
fun NavHostController.navigateToMain() {
    navigate(Routes.MAIN) { popUpTo(0) }
}
