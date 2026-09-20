package com.nobleledger.mobile.di

import android.content.Context
import com.nobleledger.mobile.data.auth.AuthEventBus
import com.nobleledger.mobile.data.auth.AuthStore
import com.nobleledger.mobile.data.remote.SessionCookieJar
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideAuthStore(@ApplicationContext context: Context): AuthStore = AuthStore(context)

    @Provides
    @Singleton
    fun provideSessionCookieJar(@ApplicationContext context: Context): SessionCookieJar =
        SessionCookieJar(context)

    @Provides
    @Singleton
    fun provideAuthEventBus(): AuthEventBus = AuthEventBus()
}
