package com.nobleledger.mobile.di

import android.content.Context
import com.nobleledger.mobile.data.auth.AuthStore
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
    fun provideAuthStore(@ApplicationContext context: Context): AuthStore =
        AuthStore(context)
}
