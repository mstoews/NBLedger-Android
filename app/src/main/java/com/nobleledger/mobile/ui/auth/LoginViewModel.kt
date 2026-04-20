package com.nobleledger.mobile.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val companyId: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSuccess: Boolean = false,
) {
    val isFormComplete: Boolean
        get() = email.isNotBlank() && password.isNotBlank() && companyId.isNotBlank()
}

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepo: AuthRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(LoginUiState())
    val ui: StateFlow<LoginUiState> = _ui.asStateFlow()

    fun onEmail(v: String) = _ui.update { it.copy(email = v, error = null) }
    fun onPassword(v: String) = _ui.update { it.copy(password = v, error = null) }
    fun onCompanyId(v: String) = _ui.update { it.copy(companyId = v, error = null) }

    fun login() {
        val state = _ui.value
        if (!state.isFormComplete || state.isLoading) return

        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            authRepo.login(
                email = state.email.trim(),
                password = state.password,
                companyId = state.companyId.trim(),
            ).onSuccess {
                _ui.update { it.copy(isLoading = false, isSuccess = true) }
            }.onFailure { t ->
                _ui.update {
                    it.copy(
                        isLoading = false,
                        error = t.localizedMessage ?: "Login failed.",
                    )
                }
            }
        }
    }
}
