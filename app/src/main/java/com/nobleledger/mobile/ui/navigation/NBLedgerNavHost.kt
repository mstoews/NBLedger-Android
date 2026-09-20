package com.nobleledger.mobile.ui.navigation

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.nobleledger.mobile.data.auth.AuthEvent
import com.nobleledger.mobile.data.auth.AuthEventBus
import com.nobleledger.mobile.data.auth.AuthStore
import com.nobleledger.mobile.data.repository.AuthRepository
import com.nobleledger.mobile.ui.auth.BiometricLockScreen
import com.nobleledger.mobile.ui.auth.LoginScreen
import com.nobleledger.mobile.ui.main.MainScaffold
import com.nobleledger.mobile.ui.theme.NBLedgerTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

object Routes {
    const val LOADING = "loading"
    const val LOGIN = "login"
    const val BIOMETRIC_LOCK = "biometric_lock"
    const val MAIN = "main"
}

@HiltViewModel
class RootViewModel @Inject constructor(
    authStore: AuthStore,
    private val auth: AuthRepository,
    authEvents: AuthEventBus,
) : ViewModel() {

    val session = authStore.session.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = null,
    )

    val events = authEvents.events

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            auth.logout()
            onDone()
        }
    }
}

@Composable
fun NBLedgerNavHost(vm: RootViewModel = hiltViewModel()) {
    val nav = rememberNavController()
    val session by vm.session.collectAsStateWithLifecycle()

    // Whether the lock screen should also rotate the session on unlock, rather
    // than merely letting the user back in.
    var sessionExpired by remember { mutableStateOf(false) }

    // The dark toggle forces dark; off follows the system setting.
    NBLedgerTheme(darkTheme = session?.darkAppearance == true || isSystemInDarkTheme()) {
        // Until DataStore has answered, showing the login screen would flash it
        // in front of an already-signed-in user on every cold start.
        val start = when {
            session == null -> Routes.LOADING
            !session!!.isLoggedIn -> Routes.LOGIN
            session!!.biometricEnabled -> Routes.BIOMETRIC_LOCK
            else -> Routes.MAIN
        }

        LaunchedEffect(start) {
            if (start != Routes.LOADING && nav.currentDestination?.route == Routes.LOADING) {
                nav.navigate(start) { popUpTo(0) }
            }
        }

        LaunchedEffect(Unit) {
            vm.events.collect { event ->
                when (event) {
                    // No refresh credential worth using — sign out for real.
                    AuthEvent.Unauthorized -> {
                        sessionExpired = false
                        vm.logout { nav.navigate(Routes.LOGIN) { popUpTo(0) } }
                    }
                    // The refresh cookie may still be good: lock the screen so
                    // an unlock can rotate the session.
                    AuthEvent.SessionExpired -> {
                        sessionExpired = true
                        nav.navigate(Routes.BIOMETRIC_LOCK) { popUpTo(0) }
                    }
                }
            }
        }

        NavHost(navController = nav, startDestination = Routes.LOADING) {
            composable(Routes.LOADING) {
                // Deliberately blank: this is one frame while DataStore reads.
            }
            composable(Routes.LOGIN) {
                LoginScreen(
                    onLoggedIn = {
                        sessionExpired = false
                        nav.navigate(Routes.MAIN) { popUpTo(0) }
                    },
                )
            }
            composable(Routes.BIOMETRIC_LOCK) {
                BiometricLockScreen(
                    sessionExpired = sessionExpired,
                    onUnlocked = {
                        sessionExpired = false
                        nav.navigate(Routes.MAIN) { popUpTo(0) }
                    },
                    onFallbackToLogin = {
                        sessionExpired = false
                        vm.logout { nav.navigate(Routes.LOGIN) { popUpTo(0) } }
                    },
                )
            }
            composable(Routes.MAIN) {
                MainScaffold(
                    onLogout = { vm.logout { nav.navigate(Routes.LOGIN) { popUpTo(0) } } },
                )
            }
        }
    }
}
