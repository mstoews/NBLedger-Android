package com.nobleledger.mobile.data.remote

import com.nobleledger.mobile.data.auth.AuthEvent
import com.nobleledger.mobile.data.auth.AuthEventBus
import com.nobleledger.mobile.data.auth.AuthStore
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Adds `Authorization: Bearer <token>` to every outbound request.
 *
 * Equivalent to Swift's `request(...)` helper in APIService.swift,
 * which sets the header on every `URLRequest`.
 */
@Singleton
class AuthInterceptor @Inject constructor(
    private val authStore: AuthStore,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = authStore.getTokenBlocking()
        val req = if (token.isNotEmpty()) {
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else original
        return chain.proceed(req)
    }
}

/**
 * Refreshes the access token on 401 and retries the original request once.
 *
 * Mirrors the Swift flow:
 *   1. On HTTP 401, call /api/token/refresh with the stored refreshToken.
 *   2. On success, persist new idToken (and optionally refreshToken) and retry once.
 *   3. On failure, clear the session and emit the appropriate auth event:
 *      - SessionExpired when a refresh token was present but the refresh failed.
 *      - Unauthorized when no refresh token was available to begin with.
 *
 * Concurrency note: OkHttp runs Authenticator on a blocking network thread and
 * serialises calls per-connection, so a short-term synchronous `runBlocking`
 * here is acceptable. We also guard against infinite loops by returning null
 * if the request already carries a refreshed token.
 */
@Singleton
class TokenAuthenticator @Inject constructor(
    private val authStore: AuthStore,
    private val authApi: AuthApi,
    private val authEvents: AuthEventBus,
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        // Avoid loops: if we've already retried with a new token, give up.
        if (responseCount(response) >= 2) return null

        val currentRefresh = authStore.getRefreshTokenBlocking()
        if (currentRefresh.isEmpty()) {
            authEvents.emit(AuthEvent.Unauthorized)
            return null
        }

        return runBlocking {
            try {
                val refreshed = authApi.refresh(RefreshTokenRequest(currentRefresh))
                authStore.updateTokens(
                    authToken = refreshed.idToken,
                    refreshToken = refreshed.refreshToken,
                )
                // Rebuild the original request with the new bearer token.
                response.request.newBuilder()
                    .header("Authorization", "Bearer ${refreshed.idToken}")
                    .build()
            } catch (t: Throwable) {
                // Refresh failed. Swift's handleUnauthorized fires SessionExpired
                // when a refresh token was present (vs. Unauthorized when none).
                authEvents.emit(AuthEvent.SessionExpired)
                null
            }
        }
    }

    private fun responseCount(response: Response): Int {
        var r: Response? = response.priorResponse
        var count = 1
        while (r != null) {
            count++
            r = r.priorResponse
        }
        return count
    }
}
