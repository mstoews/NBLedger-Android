package com.nobleledger.mobile.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.repository.AuthRepository
import com.nobleledger.mobile.ui.theme.NobleAuthGradient
import com.nobleledger.mobile.ui.theme.NobleEmeraldOnDark
import com.nobleledger.mobile.ui.theme.NobleSlateMuted
import com.nobleledger.mobile.ui.theme.NobleWarnSoft
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class BiometricLockViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {

    /**
     * Rotates the session after a successful unlock, which is what lets an
     * expired session resume without the user retyping a password. A rotation
     * that fails means the refresh credential is dead too, so the only honest
     * next step is a full login.
     */
    fun rotateThenUnlock(onUnlocked: () -> Unit, onDead: () -> Unit) {
        viewModelScope.launch {
            runCatching { auth.refreshSession() }
                .onSuccess { onUnlocked() }
                .onFailure { onDead() }
        }
    }
}

/**
 * The lock screen. Shown when biometrics are switched on, and when the session
 * expired but the refresh credential may still be good — in which case
 * unlocking is what triggers the rotation.
 */
@Composable
fun BiometricLockScreen(
    onUnlocked: () -> Unit,
    onFallbackToLogin: () -> Unit,
    sessionExpired: Boolean = false,
    vm: BiometricLockViewModel = hiltViewModel(),
) {
    val activity = LocalContext.current.findFragmentActivity()
    var failed by remember { mutableStateOf(false) }

    val succeed: () -> Unit = {
        failed = false
        if (sessionExpired) {
            vm.rotateThenUnlock(onUnlocked = onUnlocked, onDead = onFallbackToLogin)
        } else {
            onUnlocked()
        }
    }

    val authenticate: () -> Unit = remember(activity, sessionExpired) {
        {
            val host = activity
            if (host == null) {
                failed = true
            } else {
                requestBiometricAuth(
                    activity = host,
                    title = "Noble Ledger",
                    subtitle = "Unlock Noble Ledger",
                ) { outcome ->
                    when (outcome) {
                        BiometricOutcome.Success -> succeed()
                        is BiometricOutcome.Error -> failed = true
                        // Nothing enrolled on this device: biometrics cannot
                        // gate anything, so a password sign-in is the only
                        // way through.
                        BiometricOutcome.Unavailable -> onFallbackToLogin()
                    }
                }
            }
        }
    }

    // Fires on entry, matching Swift's `.task { await authenticate() }`.
    LaunchedEffect(Unit) { authenticate() }

    Box(
        Modifier
            .fillMaxSize()
            .background(NobleAuthGradient),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            CrownLockup()

            Text(
                "Noble Ledger",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )

            if (sessionExpired) {
                Text(
                    "Session expired. Verify to continue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NobleSlateMuted,
                    textAlign = TextAlign.Center,
                )
            }

            TextButton(onClick = authenticate) {
                Icon(
                    Icons.Filled.Fingerprint,
                    contentDescription = null,
                    tint = NobleEmeraldOnDark,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    "  Unlock",
                    style = MaterialTheme.typography.titleSmall,
                    color = NobleEmeraldOnDark,
                )
            }

            if (failed) {
                Text(
                    "Authentication failed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NobleWarnSoft,
                )
                TextButton(onClick = onFallbackToLogin) {
                    Text(
                        "Sign in with password",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}
