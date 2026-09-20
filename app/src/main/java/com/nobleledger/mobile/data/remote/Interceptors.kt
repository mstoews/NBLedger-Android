package com.nobleledger.mobile.data.remote

import com.nobleledger.mobile.data.auth.AuthStore
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

/** Adds `Authorization: Bearer <token>` to every outbound tenant request. */
@Singleton
class AuthInterceptor @Inject constructor(
    private val authStore: AuthStore,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = authStore.getTokenBlocking()
        if (token.isEmpty()) return chain.proceed(original)
        return chain.proceed(
            original.newBuilder().header("Authorization", "Bearer $token").build()
        )
    }
}

/**
 * Rotates the session on a 401 and retries the request once.
 *
 * Single-flight by construction. The server revokes the refresh token it was
 * handed and treats a second presentation of the same one as theft — burning
 * every session the user has. Session tokens last 15 minutes, so any screen
 * that fires several reads at once (the dashboard fires six) would otherwise
 * 401 in parallel and rotate in parallel. `@Synchronized` plus the
 * "did someone else already rotate?" check collapses those into one rotation.
 *
 * [authApi] arrives as a [Provider] to break the Dagger cycle: the auth client
 * needs the cookie jar, and this authenticator lives on the tenant client.
 */
@Singleton
class TokenAuthenticator @Inject constructor(
    private val authStore: AuthStore,
    private val authApi: Provider<AuthApi>,
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        // The request we sent carried this token; if the store now holds a
        // different one, another thread rotated while we were in flight.
        val presented = response.request.header("Authorization")?.removePrefix("Bearer ").orEmpty()
        val fresh = rotate(presented) ?: return null
        // Avoid loops: never re-send the token that was just refused.
        if (fresh == presented) return null
        return response.request.newBuilder()
            .header("Authorization", "Bearer $fresh")
            .build()
    }

    @Synchronized
    private fun rotate(presented: String): String? {
        val current = authStore.getTokenBlocking()
        if (current.isNotEmpty() && current != presented) return current

        if (!authStore.canAttemptRefreshBlocking()) return null

        return runBlocking {
            runCatching {
                val rotated = authApi.get().refresh()
                val token = rotated.sessionToken.orEmpty()
                if (token.isEmpty()) return@runCatching null
                authStore.applyRotation(
                    authToken = token,
                    sessionExpiresAt = parseTimestamp(rotated.expiresAt),
                    refreshExpiresAt = parseTimestamp(rotated.refreshExpiresAt),
                )
                token
            }.getOrNull()
        }
    }
}

/**
 * Go's `time.Time` marshals RFC3339 **with** fractional seconds, which a
 * strict second-precision parser rejects — so accept both spellings rather
 * than silently losing the expiry and forcing a full login every 15 minutes.
 *
 * Returns epoch millis, or 0 when there is nothing parseable.
 */
fun parseTimestamp(raw: String?): Long {
    if (raw.isNullOrBlank()) return 0
    return runCatching {
        OffsetDateTime.parse(raw, DateTimeFormatter.ISO_OFFSET_DATE_TIME).toInstant().toEpochMilli()
    }.getOrElse { 0 }
}
