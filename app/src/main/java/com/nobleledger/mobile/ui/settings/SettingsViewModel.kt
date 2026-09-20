package com.nobleledger.mobile.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.auth.AuthStore
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.AuthRepository
import com.nobleledger.mobile.data.repository.BankingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val userName: String = "",
    val userEmail: String = "",
    val companyName: String = "",
    val role: String? = null,
    val title: String? = null,
    val biometricEnabled: Boolean = false,
    val darkAppearance: Boolean = false,
    val isLinkingBank: Boolean = false,
    /** Non-null for exactly as long as Link should be on screen. */
    val linkToken: String? = null,
    val bankMessage: String? = null,
    val bankError: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val authStore: AuthStore,
    private val auth: AuthRepository,
    private val banking: BankingRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(SettingsUiState())
    val ui: StateFlow<SettingsUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            authStore.session.collect { session ->
                _ui.update {
                    it.copy(
                        userName = session.userName,
                        userEmail = session.userEmail,
                        companyName = session.companyName,
                        biometricEnabled = session.biometricEnabled,
                        darkAppearance = session.darkAppearance,
                    )
                }
            }
        }
        viewModelScope.launch {
            runCatching { auth.profile() }.getOrNull()?.let { profile ->
                _ui.update { it.copy(role = profile.role, title = profile.title) }
            }
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { authStore.setBiometricEnabled(enabled) }
    }

    fun setDarkAppearance(enabled: Boolean) {
        viewModelScope.launch { authStore.setDarkAppearance(enabled) }
    }

    fun connectBank() {
        if (_ui.value.isLinkingBank) return
        _ui.update { it.copy(isLinkingBank = true, bankMessage = null, bankError = null) }
        viewModelScope.launch {
            runCatching { banking.createLinkToken() }
                .onSuccess { token -> _ui.update { it.copy(linkToken = token) } }
                .onFailure { error ->
                    _ui.update { it.copy(isLinkingBank = false, bankError = error.userMessage()) }
                }
        }
    }

    /** Called once Link has been handed the token, so it cannot reopen. */
    fun onLinkLaunched() = _ui.update { it.copy(linkToken = null) }

    fun exchangePublicToken(publicToken: String) {
        viewModelScope.launch {
            runCatching { banking.exchangePublicToken(publicToken) }
                .onSuccess {
                    _ui.update {
                        it.copy(isLinkingBank = false, bankMessage = "Bank account connected successfully.")
                    }
                }
                .onFailure { error ->
                    _ui.update { it.copy(isLinkingBank = false, bankError = error.userMessage()) }
                }
        }
    }

    fun onLinkExit(message: String?) {
        _ui.update { it.copy(isLinkingBank = false, linkToken = null, bankError = message) }
    }
}
