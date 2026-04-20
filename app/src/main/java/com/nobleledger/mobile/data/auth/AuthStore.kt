package com.nobleledger.mobile.data.auth

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Replaces Swift's `@AppStorage` keys:
 *   authToken, refreshToken, userName, userEmail, companyName, tenant,
 *   isLoggedIn, biometricEnabled
 *
 * `runBlocking` usage in [getTokenBlocking]/[getTenantBlocking] is intentional —
 * OkHttp interceptors run on a blocking network thread and need a synchronous
 * read. DataStore reads are memory-backed after the first load, so this is
 * cheap in practice.
 */
private val Context.authDataStore by preferencesDataStore(name = "auth")

@Singleton
class AuthStore @Inject constructor(
    private val context: Context
) {
    private object Keys {
        val AUTH_TOKEN = stringPreferencesKey("auth_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val COMPANY_NAME = stringPreferencesKey("company_name")
        val TENANT = stringPreferencesKey("tenant")
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
    }

    data class Session(
        val authToken: String = "",
        val refreshToken: String = "",
        val userName: String = "",
        val userEmail: String = "",
        val companyName: String = "",
        val tenant: String = "",
        val isLoggedIn: Boolean = false,
        val biometricEnabled: Boolean = false,
    )

    val session: Flow<Session> = context.authDataStore.data.map { p ->
        Session(
            authToken = p[Keys.AUTH_TOKEN].orEmpty(),
            refreshToken = p[Keys.REFRESH_TOKEN].orEmpty(),
            userName = p[Keys.USER_NAME].orEmpty(),
            userEmail = p[Keys.USER_EMAIL].orEmpty(),
            companyName = p[Keys.COMPANY_NAME].orEmpty(),
            tenant = p[Keys.TENANT].orEmpty(),
            isLoggedIn = p[Keys.IS_LOGGED_IN] ?: false,
            biometricEnabled = p[Keys.BIOMETRIC_ENABLED] ?: false,
        )
    }

    suspend fun saveLogin(
        authToken: String,
        refreshToken: String,
        userName: String,
        userEmail: String,
        companyName: String,
        tenant: String,
    ) {
        context.authDataStore.edit { p ->
            p[Keys.AUTH_TOKEN] = authToken
            p[Keys.REFRESH_TOKEN] = refreshToken
            p[Keys.USER_NAME] = userName
            p[Keys.USER_EMAIL] = userEmail
            p[Keys.COMPANY_NAME] = companyName
            p[Keys.TENANT] = tenant
            p[Keys.IS_LOGGED_IN] = true
        }
    }

    suspend fun updateTokens(authToken: String, refreshToken: String? = null) {
        context.authDataStore.edit { p ->
            p[Keys.AUTH_TOKEN] = authToken
            if (refreshToken != null) p[Keys.REFRESH_TOKEN] = refreshToken
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.authDataStore.edit { p -> p[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun clear() {
        context.authDataStore.edit { it.clear() }
    }

    /** Blocking getters for interceptor use. Safe: DataStore is in-memory after first read. */
    fun getTokenBlocking(): String = runBlocking { session.first().authToken }
    fun getRefreshTokenBlocking(): String = runBlocking { session.first().refreshToken }
    fun getTenantBlocking(): String = runBlocking { session.first().tenant }
}
