package com.nobleledger.mobile.di

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.nobleledger.mobile.BuildConfig
import com.nobleledger.mobile.data.auth.AuthEventBus
import com.nobleledger.mobile.data.auth.AuthStore
import com.nobleledger.mobile.data.remote.AuthApi
import com.nobleledger.mobile.data.remote.AuthInterceptor
import com.nobleledger.mobile.data.remote.NobleLedgerApi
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

    private const val AUTH_CLIENT = "auth_client"
    private const val API_CLIENT = "api_client"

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
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY
            else HttpLoggingInterceptor.Level.NONE
        }

    /**
     * Client for /api/login and /api/token/refresh. No bearer interceptor,
     * no authenticator — these endpoints are what GIVES us tokens.
     */
    @Provides
    @Singleton
    @Named(AUTH_CLIENT)
    fun provideAuthClient(
        logging: HttpLoggingInterceptor,
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(logging)
        .build()

    /**
     * Main API client. Chain order matters:
     *   1. TenantUrlInterceptor — rewrites URL to include {tenant}/v1/
     *   2. AuthInterceptor      — attaches Bearer token
     *   3. HttpLoggingInterceptor
     *   Authenticator (not an Interceptor) handles 401s out-of-band.
     *
     * `readTimeout` is set generously here because `/agent/chat` streams SSE
     * chunks over a long-lived connection — same client is reused via
     * [AgentStreamClient].
     */
    @Provides
    @Singleton
    @Named(API_CLIENT)
    fun provideApiClient(
        tenant: TenantUrlInterceptor,
        auth: AuthInterceptor,
        authenticator: TokenAuthenticator,
        logging: HttpLoggingInterceptor,
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.MINUTES) // SSE streams may be idle for a while
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.MINUTES)
        .addInterceptor(tenant)
        .addInterceptor(auth)
        .addInterceptor(logging)
        .authenticator(authenticator)
        .build()

    @Provides
    @Singleton
    fun provideAuthApi(
        @Named(AUTH_CLIENT) client: OkHttpClient,
        json: Json,
    ): AuthApi {
        val contentType = "application/json".toMediaType()
        return Retrofit.Builder()
            .baseUrl(BuildConfig.NBLEDGER_HOST.trimEnd('/') + "/")
            .client(client)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
            .create(AuthApi::class.java)
    }

    @Provides
    @Singleton
    fun provideNobleLedgerApi(
        @Named(API_CLIENT) client: OkHttpClient,
        json: Json,
    ): NobleLedgerApi {
        val contentType = "application/json".toMediaType()
        return Retrofit.Builder()
            .baseUrl(BuildConfig.NBLEDGER_HOST.trimEnd('/') + "/")
            .client(client)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
            .create(NobleLedgerApi::class.java)
    }

    /** Exposed for the SSE streaming client which bypasses Retrofit. */
    @Provides
    @Singleton
    fun provideOkHttpForStreaming(
        @Named(API_CLIENT) client: OkHttpClient,
    ): OkHttpClient = client

    /** AuthEventBus is constructor-injectable, but declared here for clarity. */
    @Provides @Singleton fun provideAuthEventBus(): AuthEventBus = AuthEventBus()
}
