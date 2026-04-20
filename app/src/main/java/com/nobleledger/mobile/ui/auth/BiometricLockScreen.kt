package com.nobleledger.mobile.ui.auth

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.nobleledger.mobile.ui.theme.BrandAccent
import com.nobleledger.mobile.ui.theme.BrandDeep
import com.nobleledger.mobile.ui.theme.BrandMid

sealed class BiometricOutcome {
    data object Success : BiometricOutcome()
    data class Error(val message: String) : BiometricOutcome()
    data object Unavailable : BiometricOutcome()
}

/**
 * Walks up the ContextWrapper chain to find the hosting Activity.
 * LocalActivity is only available on activity-compose 1.10+, so we do this
 * the portable way to stay compatible with a wider range of toolchains.
 */
private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> this.baseContext.findFragmentActivity()
    else -> null
}

/**
 * Fires the system biometric prompt. Equivalent to Swift's
 * `LAContext.evaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, ...)`.
 *
 * Notes on minSdk 24:
 *   - BiometricPrompt requires the hosting Activity to be a FragmentActivity.
 *     [MainActivity] extends ComponentActivity which IS a FragmentActivity
 *     transitively, so this works — just don't cast to AppCompatActivity.
 *   - We allow BIOMETRIC_STRONG or BIOMETRIC_WEAK for broader device coverage.
 *     On highly-sensitive flows, tighten to BIOMETRIC_STRONG only.
 */
fun requestBiometricAuth(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    negativeButtonText: String,
    onResult: (BiometricOutcome) -> Unit,
) {
    val biometricManager = BiometricManager.from(activity)
    val authenticators =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
    val canAuth = biometricManager.canAuthenticate(authenticators)
    if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
        onResult(BiometricOutcome.Unavailable)
        return
    }

    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) =
                onResult(BiometricOutcome.Error(errString.toString()))

            override fun onAuthenticationFailed() =
                onResult(BiometricOutcome.Error("Authentication failed."))

            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) =
                onResult(BiometricOutcome.Success)
        }
    )

    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        .setNegativeButtonText(negativeButtonText)
        .setAllowedAuthenticators(authenticators)
        .build()

    prompt.authenticate(info)
}

@Composable
fun BiometricLockScreen(
    onUnlocked: () -> Unit,
    onFallbackToLogin: () -> Unit,
) {
    val activity = LocalContext.current.findFragmentActivity()
    var failed by remember { mutableStateOf(false) }

    // Fire biometric prompt automatically on first composition,
    // mirroring Swift's `.task { if needsBiometric { await authenticate() } }`.
    LaunchedEffect(Unit) {
        val act = activity ?: run {
            failed = true
            return@LaunchedEffect
        }
        requestBiometricAuth(
            activity = act,
            title = "Noble Ledger",
            subtitle = "Unlock Noble Ledger",
            negativeButtonText = "Cancel",
        ) { outcome ->
            when (outcome) {
                BiometricOutcome.Success -> onUnlocked()
                is BiometricOutcome.Error -> failed = true
                BiometricOutcome.Unavailable -> onFallbackToLogin()
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(BrandDeep, BrandMid))),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.padding(horizontal = 32.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Fingerprint,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(72.dp),
            )
            Text(
                "Noble Ledger",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
            )

            if (failed) {
                Text(
                    "Authentication failed.",
                    color = Color(0xFFFF6B6B),
                    fontSize = 14.sp,
                )
                Button(
                    onClick = {
                        val act = activity ?: return@Button
                        failed = false
                        requestBiometricAuth(
                            activity = act,
                            title = "Noble Ledger",
                            subtitle = "Unlock Noble Ledger",
                            negativeButtonText = "Cancel",
                        ) { outcome ->
                            when (outcome) {
                                BiometricOutcome.Success -> onUnlocked()
                                else -> failed = true
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandAccent),
                ) {
                    Text("Try Again", fontWeight = FontWeight.SemiBold, color = Color.White)
                }
                TextButton(onClick = onFallbackToLogin) {
                    Text(
                        "Sign in with password",
                        color = Color.White.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}
