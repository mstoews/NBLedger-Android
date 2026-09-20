package com.nobleledger.mobile.di

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.nobleledger.mobile.BuildConfig
import com.nobleledger.mobile.data.remote.AuthApi
import com.nobleledger.mobile.data.remote.AuthInterceptor
import com.nobleledger.mobile.data.remote.ErrorInterceptor
import com.nobleledger.mobile.data.remote.NobleLedgerApi
import com.nobleledger.mobile.data.remote.SessionCookieJar
import com.nobleledger.mobile.data.remote.TenantUrlInterceptor
import com.nobleledger.mobile.data.remote.TokenAuthenticator
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    const val AUTH_CLIENT = "auth_client"
    const val API_CLIENT = "api_client"
    const val PLAIN_CLIENT = "plain_client"

    private val baseUrl: String get() = BuildConfig.NBLEDGER_HOST.trimEnd('/') + "/"

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
        encodeDefaults = false
    }

    @Provides
    @Singleton
    fun provideLoggingInterceptor(): HttpLoggingInterceptor =
        HttpLoggingInterceptor().apply {
            // BASIC even in debug: BODY would put ledger rows and bearer
            // tokens in logcat.
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
            else HttpLoggingInterceptor.Level.NONE
        }

    /**
     * Client for the `/v1/auth` routes. No bearer interceptor and no authenticator —
     * these endpoints are what GIVES us a session. It does carry the cookie
     * jar, because refresh authenticates with the HttpOnly cookie login set.
     */
    @Provides
    @Singleton
    @Named(AUTH_CLIENT)
    fun provideAuthClient(
        cookieJar: SessionCookieJar,
        error: ErrorInterceptor,
        logging: HttpLoggingInterceptor,
    ): OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(error)
        .addInterceptor(logging)
        .build()

    /**
     * Main tenant client. Interceptor order matters — the first one added is
     * the outermost:
     *   1. ErrorInterceptor  — sees the FINAL response, after the authenticator
     *                          has had its chance to rotate and retry.
     *   2. TenantUrlInterceptor — rewrites the path to {tenant}/v1/…
     *   3. AuthInterceptor   — attaches the bearer token.
     *
     * `readTimeout` is generous because `/agent/chat` streams SSE over a
     * long-lived connection on this same client.
     */
    @Provides
    @Singleton
    @Named(API_CLIENT)
    fun provideApiClient(
        error: ErrorInterceptor,
        tenant: TenantUrlInterceptor,
        auth: AuthInterceptor,
        authenticator: TokenAuthenticator,
        cookieJar: SessionCookieJar,
        logging: HttpLoggingInterceptor,
    ): OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.MINUTES)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.MINUTES)
        .addInterceptor(error)
        .addInterceptor(tenant)
        .addInterceptor(auth)
        .addInterceptor(logging)
        .authenticator(authenticator)
        .build()

    /**
     * Bare client for signed storage URLs. The signed URL carries its own
     * auth, so no bearer header, no tenant rewrite and no cookies go with it.
     */
    @Provides
    @Singleton
    @Named(PLAIN_CLIENT)
    fun providePlainClient(
        logging: HttpLoggingInterceptor,
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.MINUTES)
        .writeTimeout(2, TimeUnit.MINUTES)
        .addInterceptor(logging)
        .build()

    @Provides
    @Singleton
    fun provideAuthApi(
        @Named(AUTH_CLIENT) client: OkHttpClient,
        json: Json,
    ): AuthApi = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(AuthApi::class.java)

    @Provides
    @Singleton
    fun provideNobleLedgerApi(
        @Named(API_CLIENT) client: OkHttpClient,
        json: Json,
    ): NobleLedgerApi = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(NobleLedgerApi::class.java)
}
