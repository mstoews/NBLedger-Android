package com.nobleledger.mobile.data.auth

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The device's copy of the session, replacing Swift's `@AppStorage` /
 * `UserDefaults` keys.
 *
 * The refresh token is deliberately absent: the server delivers it as an
 * HttpOnly cookie that this process cannot read. [refreshExpiresAt] is the
 * client's only visibility into it — the expiry handed back at login is how we
 * decide whether a rotation is still worth a round trip.
 *
 * A [cached] snapshot is kept so OkHttp interceptors, which run on blocking
 * network threads, can read the token and tenant without awaiting DataStore.
 */
private val Context.authDataStore by preferencesDataStore(name = "auth")

@Singleton
class AuthStore @Inject constructor(
    private val context: Context,
) {
    private object Keys {
        val AUTH_TOKEN = stringPreferencesKey("auth_token")
        val TENANT = stringPreferencesKey("tenant")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val COMPANY_NAME = stringPreferencesKey("company_name")
        val SESSION_EXPIRES_AT = longPreferencesKey("session_expires_at")
        val REFRESH_EXPIRES_AT = longPreferencesKey("refresh_expires_at")
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val DARK_APPEARANCE = booleanPreferencesKey("dark_appearance")

        /**
         * The remembered workspace. These two deliberately survive [clear] so
         * the login screen can offer the workspace back instead of making the
         * user retype it after every sign-out.
         */
        val LAST_TENANT = stringPreferencesKey("last_tenant")
        val LAST_COMPANY_NAME = stringPreferencesKey("last_company_name")
    }

    data class Session(
        val authToken: String = "",
        val tenant: String = "",
        val userName: String = "",
        val userEmail: String = "",
        val companyName: String = "",
        /** Epoch millis, 0 when unknown. */
        val sessionExpiresAt: Long = 0,
        /** Epoch millis, 0 when unknown. */
        val refreshExpiresAt: Long = 0,
        val isLoggedIn: Boolean = false,
        val biometricEnabled: Boolean = false,
        val darkAppearance: Boolean = false,
        /** Offered back on the login screen; survives sign-out. */
        val lastTenant: String = "",
        val lastCompanyName: String = "",
    ) {
        /**
         * Whether rotating the session is still worth a round trip. False once
         * the refresh cookie's advertised lifetime has run out, which is the
         * signal to demand a full login rather than locking to biometrics.
         */
        val canAttemptRefresh: Boolean
            get() = refreshExpiresAt > System.currentTimeMillis()
    }

    @Volatile
    private var cached: Session? = null

    val session: Flow<Session> = context.authDataStore.data
        .map { it.toSession() }
        .onEach { cached = it }

    private fun Preferences.toSession() = Session(
        authToken = this[Keys.AUTH_TOKEN].orEmpty(),
        tenant = this[Keys.TENANT].orEmpty(),
        userName = this[Keys.USER_NAME].orEmpty(),
        userEmail = this[Keys.USER_EMAIL].orEmpty(),
        companyName = this[Keys.COMPANY_NAME].orEmpty(),
        sessionExpiresAt = this[Keys.SESSION_EXPIRES_AT] ?: 0,
        refreshExpiresAt = this[Keys.REFRESH_EXPIRES_AT] ?: 0,
        isLoggedIn = this[Keys.IS_LOGGED_IN] ?: false,
        biometricEnabled = this[Keys.BIOMETRIC_ENABLED] ?: false,
        darkAppearance = this[Keys.DARK_APPEARANCE] ?: false,
        lastTenant = this[Keys.LAST_TENANT].orEmpty(),
        lastCompanyName = this[Keys.LAST_COMPANY_NAME].orEmpty(),
    )

    /**
     * Records a login. The tenant is only adopted once the server has accepted
     * it — a rejected login must not repoint the app.
     */
    suspend fun saveLogin(
        authToken: String,
        tenant: String,
        sessionExpiresAt: Long,
        refreshExpiresAt: Long,
        userName: String = "",
        userEmail: String = "",
        companyName: String = "",
    ) {
        edit { p ->
            p[Keys.AUTH_TOKEN] = authToken
            p[Keys.TENANT] = tenant
            p[Keys.IS_LOGGED_IN] = true
            if (sessionExpiresAt > 0) p[Keys.SESSION_EXPIRES_AT] = sessionExpiresAt
            if (refreshExpiresAt > 0) p[Keys.REFRESH_EXPIRES_AT] = refreshExpiresAt
            p[Keys.USER_NAME] = userName
            p[Keys.USER_EMAIL] = userEmail
            p[Keys.COMPANY_NAME] = companyName
            p[Keys.LAST_TENANT] = tenant
            if (companyName.isNotEmpty()) p[Keys.LAST_COMPANY_NAME] = companyName
        }
    }

    /**
     * Installs a rotated session. [refreshExpiresAt] is only ever extended,
     * never cleared: a rotation response that omits it must not shorten the
     * credential we still hold.
     */
    suspend fun applyRotation(authToken: String, sessionExpiresAt: Long, refreshExpiresAt: Long) {
        edit { p ->
            p[Keys.AUTH_TOKEN] = authToken
            if (sessionExpiresAt > 0) p[Keys.SESSION_EXPIRES_AT] = sessionExpiresAt
            if (refreshExpiresAt > 0) p[Keys.REFRESH_EXPIRES_AT] = refreshExpiresAt
        }
    }

    /** Fills in the display fields the shell renders, learned from /profile. */
    suspend fun saveProfile(userName: String, userEmail: String, companyName: String) {
        edit { p ->
            if (userName.isNotEmpty()) p[Keys.USER_NAME] = userName
            if (userEmail.isNotEmpty()) p[Keys.USER_EMAIL] = userEmail
            if (companyName.isNotEmpty()) {
                p[Keys.COMPANY_NAME] = companyName
                p[Keys.LAST_COMPANY_NAME] = companyName
            }
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) = edit { it[Keys.BIOMETRIC_ENABLED] = enabled }

    suspend fun setDarkAppearance(enabled: Boolean) = edit { it[Keys.DARK_APPEARANCE] = enabled }

    /**
     * Drops every trace of the session held on this device, keeping only the
     * remembered workspace and the appearance preference — neither is a
     * credential, and losing them makes signing back in worse for no gain.
     */
    suspend fun clear() {
        val kept = snapshot()
        context.authDataStore.edit { p ->
            p.clear()
            if (kept.lastTenant.isNotEmpty()) p[Keys.LAST_TENANT] = kept.lastTenant
            if (kept.lastCompanyName.isNotEmpty()) p[Keys.LAST_COMPANY_NAME] = kept.lastCompanyName
            if (kept.darkAppearance) p[Keys.DARK_APPEARANCE] = true
        }
        cached = Session(
            lastTenant = kept.lastTenant,
            lastCompanyName = kept.lastCompanyName,
            darkAppearance = kept.darkAppearance,
        )
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        val updated = context.authDataStore.edit(block)
        cached = updated.toSession()
    }

    // ── Synchronous reads for interceptors ────────────────────────────────

    /**
     * The last known session. Falls back to a blocking DataStore read on the
     * very first call, before any collector has populated the cache.
     */
    fun snapshot(): Session = cached ?: runBlocking {
        context.authDataStore.data.first().toSession().also { cached = it }
    }

    fun getTokenBlocking(): String = snapshot().authToken
    fun getTenantBlocking(): String = snapshot().tenant
    fun canAttemptRefreshBlocking(): Boolean = snapshot().canAttemptRefresh
}
