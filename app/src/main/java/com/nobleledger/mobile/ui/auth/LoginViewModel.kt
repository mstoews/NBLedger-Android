package com.nobleledger.mobile.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.auth.AuthStore
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.AuthRepository
import com.nobleledger.mobile.data.repository.LoginOutcome
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val workspace: String = "",
    /** The company name behind the remembered workspace, when we know it. */
    val rememberedCompany: String = "",
    val isEditingWorkspace: Boolean = true,
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSuccess: Boolean = false,
) {
    val tenant: String get() = workspace.trim()
    val canLogIn: Boolean
        get() = email.isNotEmpty() && password.isNotEmpty() && tenant.isNotEmpty()
}

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val authStore: AuthStore,
) : ViewModel() {

    private val _ui = MutableStateFlow(LoginUiState())
    val ui: StateFlow<LoginUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            // The remembered workspace, so a returning user only types their
            // credentials.
            val session = authStore.session.first()
            _ui.update {
                it.copy(
                    workspace = session.lastTenant,
                    rememberedCompany = session.lastCompanyName,
                    isEditingWorkspace = session.lastTenant.isEmpty(),
                )
            }
        }
    }

    fun onEmail(value: String) = _ui.update { it.copy(email = value, error = null) }
    fun onPassword(value: String) = _ui.update { it.copy(password = value, error = null) }
    fun onWorkspace(value: String) = _ui.update { it.copy(workspace = value, error = null) }
    fun editWorkspace() = _ui.update { it.copy(isEditingWorkspace = true) }
    fun commitWorkspace() = _ui.update {
        if (it.tenant.isEmpty()) it else it.copy(isEditingWorkspace = false)
    }

    fun login() {
        val state = _ui.value
        if (!state.canLogIn || state.isLoading) return

        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching {
                auth.login(
                    tenant = state.tenant,
                    email = state.email.trim(),
                    password = state.password,
                )
            }.onSuccess { outcome ->
                when (outcome) {
                    is LoginOutcome.Session ->
                        _ui.update { it.copy(isLoading = false, isSuccess = true) }

                    // The server issued a challenge instead of a session.
                    // Finishing it needs /v1/auth/mfa/select + /mfa/verify,
                    // which this app does not implement yet — say so plainly
                    // rather than leaving the user on a screen that cannot
                    // proceed.
                    is LoginOutcome.MfaRequired -> _ui.update {
                        it.copy(
                            isLoading = false,
                            error = "This account uses two-factor authentication, which the " +
                                "app can't complete yet. Sign in on the web for now.",
                        )
                    }
                }
            }.onFailure { error ->
                _ui.update { it.copy(isLoading = false, error = error.userMessage()) }
            }
        }
    }
}
