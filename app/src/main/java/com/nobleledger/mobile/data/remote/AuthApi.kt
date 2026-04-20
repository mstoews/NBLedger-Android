package com.nobleledger.mobile.data.remote

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * Login and token-refresh endpoints. These sit on the flat `/api/...` path,
 * NOT under the tenant slug, so they're a separate Retrofit service instance
 * without the AuthInterceptor attached (see NetworkModule).
 */
interface AuthApi {

    @POST("api/login")
    suspend fun login(@Body body: LoginRequest): JsonObject

    @POST("api/token/refresh")
    suspend fun refresh(@Body body: RefreshTokenRequest): RefreshTokenResponse
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class LoginRequest(
    // Capitalisation matches Swift: the Go backend expects "Email", "Password"
    @SerialName("Email") val email: String,
    @SerialName("Password") val password: String,
    // @EncodeDefault forces this to serialize even though the Json config
    // has `encodeDefaults = false` — the Firebase-style login endpoint needs it.
    @EncodeDefault val returnSecureToken: Boolean = true,
)

@Serializable
data class RefreshTokenRequest(val refreshToken: String)

@Serializable
data class RefreshTokenResponse(
    val idToken: String,
    val refreshToken: String? = null,
)
