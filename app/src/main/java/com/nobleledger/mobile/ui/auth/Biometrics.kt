package com.nobleledger.mobile.ui.auth

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

sealed interface BiometricOutcome {
    data object Success : BiometricOutcome
    data class Error(val message: String) : BiometricOutcome
    /** No enrolled biometric, or no hardware. */
    data object Unavailable : BiometricOutcome
}

/**
 * Walks up the ContextWrapper chain to the hosting activity.
 *
 * [BiometricPrompt] requires a [FragmentActivity] — plain `ComponentActivity`
 * is NOT one, which is why `MainActivity` extends `FragmentActivity`.
 */
tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

/** Biometric only — the unlock gate, equivalent to iOS's `.deviceOwnerAuthenticationWithBiometrics`. */
private const val BIOMETRIC_ONLY =
    BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK

/** Biometric or device credential — the action gate, iOS's `.deviceOwnerAuthentication`. */
private const val BIOMETRIC_OR_CREDENTIAL =
    BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL

fun requestBiometricAuth(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    negativeButtonText: String? = "Cancel",
    allowDeviceCredential: Boolean = false,
    onResult: (BiometricOutcome) -> Unit,
) {
    val authenticators = if (allowDeviceCredential) BIOMETRIC_OR_CREDENTIAL else BIOMETRIC_ONLY
    if (BiometricManager.from(activity).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
        onResult(BiometricOutcome.Unavailable)
        return
    }

    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) =
                onResult(BiometricOutcome.Error(errString.toString()))

            // Not terminal: the prompt stays up for another attempt, so this
            // deliberately does not report a result.
            override fun onAuthenticationFailed() = Unit

            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) =
                onResult(BiometricOutcome.Success)
        },
    )

    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        .setAllowedAuthenticators(authenticators)
        .apply {
            // A negative button and DEVICE_CREDENTIAL are mutually exclusive:
            // the credential fallback IS the negative action.
            if (!allowDeviceCredential && negativeButtonText != null) {
                setNegativeButtonText(negativeButtonText)
            }
        }
        .build()

    prompt.authenticate(info)
}

/**
 * Face/fingerprint or device passcode in front of a ledger mutation — sign-off,
 * booking, posting a payment.
 *
 * Devices with no local authentication available do NOT block the action: the
 * server still enforces roles and separation of duties, and refusing here would
 * lock a legitimate user out of their own books over a missing sensor. Mirrors
 * `BiometricGate.confirm` in the iOS app.
 */
object BiometricGate {
    suspend fun confirm(activity: FragmentActivity?, reason: String): Boolean {
        if (activity == null) return true
        val manager = BiometricManager.from(activity)
        if (manager.canAuthenticate(BIOMETRIC_OR_CREDENTIAL) != BiometricManager.BIOMETRIC_SUCCESS) {
            return true
        }
        return suspendCancellableCoroutine { continuation ->
            requestBiometricAuth(
                activity = activity,
                title = "Confirm",
                subtitle = reason,
                allowDeviceCredential = true,
            ) { outcome ->
                if (continuation.isActive) continuation.resume(outcome is BiometricOutcome.Success)
            }
        }
    }
}
