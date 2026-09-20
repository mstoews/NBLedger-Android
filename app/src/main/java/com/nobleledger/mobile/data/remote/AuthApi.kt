package com.nobleledger.mobile.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

/**
 * Session auth (`/v1/auth`). This sits OUTSIDE the tenant group: the tenant
 * travels in the login body and comes from the session row on every call after
 * that.
 *
 * These endpoints are how a session is obtained in the first place, so they
 * ride a client with no bearer interceptor and no authenticator — but they DO
 * share the cookie jar, because `refresh` authenticates with the HttpOnly
 * refresh cookie that `login` set.
 */
interface AuthApi {

    @POST("v1/auth/login")
    suspend fun login(@Body body: LoginRequest): SessionResponse

    /**
     * Rotates the session token. No body and no bearer: the credential is the
     * HttpOnly refresh cookie stored from the login response.
     */
    @POST("v1/auth/refresh")
    suspend fun refresh(): SessionResponse

    @POST("v1/auth/logout")
    suspend fun logout(@Header("Authorization") bearer: String)
}

@Serializable
data class LoginRequest(
    val tenant: String,
    val email: String,
    val password: String,
)

/** One confirmed second factor, as offered by an MFA challenge. */
@Serializable
data class MfaFactor(
    val id: String,
    val type: String,
    val hint: String? = null,
)

/**
 * Shared by login and refresh — the server returns the same object for both.
 * `refresh_token` is deliberately absent: the server blanks it out of the body
 * and sets it as an HttpOnly cookie instead.
 */
@Serializable
data class SessionResponse(
    @SerialName("session_token") val sessionToken: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("refresh_expires_at") val refreshExpiresAt: String? = null,
    val scope: String? = null,
    @SerialName("mfa_required") val mfaRequired: Boolean? = null,
    @SerialName("challenge_id") val challengeId: String? = null,
    val factors: List<MfaFactor> = emptyList(),
)
