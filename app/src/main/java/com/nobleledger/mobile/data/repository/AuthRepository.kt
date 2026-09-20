package com.nobleledger.mobile.data.repository

import com.nobleledger.mobile.data.auth.AuthStore
import com.nobleledger.mobile.data.remote.AuthApi
import com.nobleledger.mobile.data.remote.LoginRequest
import com.nobleledger.mobile.data.remote.MfaFactor
import com.nobleledger.mobile.data.remote.NobleApiException
import com.nobleledger.mobile.data.remote.NobleLedgerApi
import com.nobleledger.mobile.data.remote.SessionCookieJar
import com.nobleledger.mobile.data.remote.parseTimestamp
import javax.inject.Inject
import javax.inject.Singleton

/** What `POST /v1/auth/login` answered. */
sealed interface LoginOutcome {
    /** A session was issued and is now installed on this client. */
    data object Session : LoginOutcome

    /**
     * The account has confirmed factors, so the server issued a challenge
     * instead of a session. Completing it needs /v1/auth/mfa/select and
     * /mfa/verify, which this app does not implement yet.
     */
    data class MfaRequired(val challengeId: String, val factors: List<MfaFactor>) : LoginOutcome
}

@Singleton
class AuthRepository @Inject constructor(
    private val authApi: AuthApi,
    private val api: NobleLedgerApi,
    private val authStore: AuthStore,
    private val cookieJar: SessionCookieJar,
) {

    /**
     * Logs in against the session contract. The tenant travels in the body,
     * not the URL, and is only adopted as this client's tenant once the server
     * has accepted it — a rejected login must not repoint the app.
     */
    suspend fun login(tenant: String, email: String, password: String): LoginOutcome {
        if (isReservedTenant(tenant)) {
            throw NobleApiException.Server(
                400,
                "\"$tenant\" is not a workspace. Enter your company's workspace name."
            )
        }

        val response = authApi.login(LoginRequest(tenant = tenant, email = email, password = password))

        if (response.mfaRequired == true) {
            return LoginOutcome.MfaRequired(response.challengeId.orEmpty(), response.factors)
        }

        val token = response.sessionToken.orEmpty()
        if (token.isEmpty()) {
            throw NobleApiException.Server(0, "Login returned no session token.")
        }

        // A platform session authenticates /admin/v1 only and is refused by
        // every tenant route, so accepting it would hand the user an app in
        // which nothing loads and every screen shows a permission error.
        if (response.scope == "platform") {
            throw NobleApiException.Server(
                403,
                "This account is a platform operator with no access to \"$tenant\"."
            )
        }

        authStore.saveLogin(
            authToken = token,
            tenant = tenant,
            sessionExpiresAt = parseTimestamp(response.expiresAt),
            refreshExpiresAt = parseTimestamp(response.refreshExpiresAt),
            userEmail = email,
        )

        // The session login response carries no display name or company, so
        // /profile is where the shell learns them. Best effort: a profile read
        // that fails — or a role without `profile.read` — still leaves a
        // perfectly usable session, so fall back to the email's local part
        // rather than showing the user a blank name.
        val profile = runCatching { api.fetchMyProfile() }.getOrNull()
        authStore.saveProfile(
            userName = profile?.bestDisplayName?.takeIf { it.isNotEmpty() }
                ?: email.substringBefore('@'),
            userEmail = profile?.email?.takeIf { it.isNotEmpty() } ?: email,
            companyName = profile?.company.orEmpty(),
        )

        return LoginOutcome.Session
    }

    /**
     * Rotates the session by hand — what the biometric unlock does after an
     * expiry, so the user gets back in without retyping a password.
     */
    suspend fun refreshSession() {
        val rotated = authApi.refresh()
        val token = rotated.sessionToken.orEmpty()
        if (token.isEmpty()) throw NobleApiException.Unauthorized()
        authStore.applyRotation(
            authToken = token,
            sessionExpiresAt = parseTimestamp(rotated.expiresAt),
            refreshExpiresAt = parseTimestamp(rotated.refreshExpiresAt),
        )
    }

    /**
     * Revokes the session server-side, then clears the local copy. Best effort
     * on the network half: a failed call still drops the credentials held here,
     * because the alternative is a device that thinks it is still signed in.
     */
    suspend fun logout() {
        val token = authStore.getTokenBlocking()
        if (token.isNotEmpty()) {
            runCatching { authApi.logout("Bearer $token") }
        }
        // The refresh token is HttpOnly, so clearing the jar is the only way
        // to discard it locally.
        cookieJar.clear()
        authStore.clear()
    }

    suspend fun profile() = api.fetchMyProfile()

    companion object {
        /**
         * Schemas a request may never be scoped to, mirroring the server's
         * `isReservedSchema`. Checked at login so the user gets an actionable
         * message instead of a round trip that always fails.
         */
        fun isReservedTenant(candidate: String): Boolean {
            val name = candidate.lowercase()
            return name == "public" || name == "information_schema" || name.startsWith("pg_")
        }
    }
}
