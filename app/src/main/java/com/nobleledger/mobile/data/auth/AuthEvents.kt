package com.nobleledger.mobile.data.auth

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class AuthEvent {
    /** JWT expired but refresh token is still present — lock screen + re-auth with biometrics. */
    SessionExpired,
    /** No refresh token, or refresh failed — force full logout back to LoginScreen. */
    Unauthorized,
}

/**
 * Replaces the Swift `onUnauthorized` / `onSessionExpired` closures on `APIService`.
 * Interceptors emit, the UI layer (usually the root Nav container) collects and reacts.
 */
@Singleton
class AuthEventBus @Inject constructor() {
    private val _events = MutableSharedFlow<AuthEvent>(
        replay = 0,
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<AuthEvent> = _events.asSharedFlow()

    fun emit(event: AuthEvent) {
        _events.tryEmit(event)
    }
}
