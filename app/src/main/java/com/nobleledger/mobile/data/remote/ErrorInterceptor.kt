package com.nobleledger.mobile.data.remote

import com.nobleledger.mobile.data.auth.AuthEvent
import com.nobleledger.mobile.data.auth.AuthEventBus
import com.nobleledger.mobile.data.auth.AuthStore
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Turns non-2xx responses into [NobleApiException]s, so every call site gets a
 * typed failure with the server's own message instead of Retrofit's opaque
 * `HttpException`.
 *
 * Registered as the OUTERMOST application interceptor: OkHttp runs the
 * authenticator below this layer, so a 401 observed here has already survived
 * a refresh attempt and means the session is really gone.
 */
@Singleton
class ErrorInterceptor @Inject constructor(
    private val authStore: AuthStore,
    private val authEvents: AuthEventBus,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        if (response.isSuccessful) return response

        // peekBody leaves the stream intact for anyone else in the chain.
        val body = runCatching { response.peekBody(MAX_ERROR_BODY).string() }.getOrNull()
        response.close()

        val error = NobleApiException.from(response.code, body)
        // A 401 from the auth routes themselves is a failed login or a refused
        // rotation, which the caller already handles. Emitting here would lock
        // the app to a biometric screen whose only action is the rotation that
        // just failed.
        val isAuthRoute = request.url.encodedPath.startsWith("/v1/auth/")
        if (error is NobleApiException.Unauthorized && !isAuthRoute) {
            // Mirrors Swift's handleUnauthorized: keep the session locked if the
            // refresh credential might still be good, otherwise sign out.
            authEvents.emit(
                if (authStore.canAttemptRefreshBlocking()) AuthEvent.SessionExpired
                else AuthEvent.Unauthorized
            )
        }
        throw error
    }

    private companion object {
        const val MAX_ERROR_BODY = 64L * 1024
    }
}
