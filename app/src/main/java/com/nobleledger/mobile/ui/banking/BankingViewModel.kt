package com.nobleledger.mobile.ui.banking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.BankAccount
import com.nobleledger.mobile.data.model.CashMovement
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.BankingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class BankingUiState(
    val accounts: List<BankAccount> = emptyList(),
    val movements: List<CashMovement> = emptyList(),
    val selectedAccountId: String? = null,
    val outstandingOnly: Boolean = false,
    val isLoadingAccounts: Boolean = false,
    val isLoadingMovements: Boolean = false,
    val isSyncing: Boolean = false,
    val isLinkingBank: Boolean = false,
    val linkToken: String? = null,
    val error: String? = null,
) {
    val selectedAccount: BankAccount?
        get() = accounts.firstOrNull { it.id == selectedAccountId }
}

@HiltViewModel
class BankingViewModel @Inject constructor(
    private val banking: BankingRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(BankingUiState())
    val ui: StateFlow<BankingUiState> = _ui.asStateFlow()

    init {
        loadAccounts()
    }

    fun loadAccounts() {
        _ui.update { it.copy(isLoadingAccounts = true, error = null) }
        viewModelScope.launch {
            runCatching { banking.accounts() }
                .onSuccess { accounts ->
                    _ui.update { state ->
                        state.copy(
                            accounts = accounts,
                            isLoadingAccounts = false,
                            selectedAccountId = state.selectedAccountId ?: accounts.firstOrNull()?.id,
                        )
                    }
                    if (_ui.value.selectedAccountId != null) loadMovements()
                }
                .onFailure { error ->
                    _ui.update { it.copy(isLoadingAccounts = false, error = error.userMessage()) }
                }
        }
    }

    fun selectAccount(account: BankAccount) {
        _ui.update { it.copy(selectedAccountId = account.id) }
        loadMovements()
    }

    fun setOutstandingOnly(enabled: Boolean) {
        _ui.update { it.copy(outstandingOnly = enabled) }
        loadMovements()
    }

    /**
     * Reads one account's movements. The server scopes by account and demands
     * a date range, so there is no "all accounts" list to filter client-side.
     */
    fun loadMovements() {
        val accountId = _ui.value.selectedAccountId
        if (accountId == null) {
            _ui.update { it.copy(movements = emptyList()) }
            return
        }
        _ui.update { it.copy(isLoadingMovements = true) }
        viewModelScope.launch {
            val to = LocalDate.now()
            runCatching {
                banking.cashMovements(
                    bankAccountId = accountId,
                    from = to.minusDays(WINDOW_DAYS.toLong()),
                    to = to,
                    outstandingOnly = _ui.value.outstandingOnly,
                )
            }
                .onSuccess { movements ->
                    _ui.update { it.copy(movements = movements, isLoadingMovements = false) }
                }
                .onFailure { error ->
                    _ui.update { it.copy(isLoadingMovements = false, error = error.userMessage()) }
                }
        }
    }

    /**
     * Ingest is normally webhook-driven; this covers an Item whose webhook
     * Plaid cannot reach, which is why it is a button and not an on-appear
     * side effect.
     */
    fun syncNow() {
        if (_ui.value.isSyncing) return
        _ui.update { it.copy(isSyncing = true, error = null) }
        viewModelScope.launch {
            runCatching { banking.syncTransactions() }
                .onFailure { error -> _ui.update { it.copy(error = error.userMessage()) } }
            _ui.update { it.copy(isSyncing = false) }
            loadMovements()
        }
    }

    fun connectBank() {
        if (_ui.value.isLinkingBank) return
        _ui.update { it.copy(isLinkingBank = true, error = null) }
        viewModelScope.launch {
            runCatching { banking.createLinkToken() }
                .onSuccess { token -> _ui.update { it.copy(linkToken = token) } }
                .onFailure { error ->
                    _ui.update { it.copy(isLinkingBank = false, error = error.userMessage()) }
                }
        }
    }

    fun onLinkLaunched() = _ui.update { it.copy(linkToken = null) }

    fun exchangePublicToken(publicToken: String) {
        viewModelScope.launch {
            runCatching { banking.exchangePublicToken(publicToken) }
                .onFailure { error -> _ui.update { it.copy(error = error.userMessage()) } }
            _ui.update { it.copy(isLinkingBank = false) }
            loadAccounts()
        }
    }

    fun onLinkExit(message: String?) {
        _ui.update { it.copy(isLinkingBank = false, linkToken = null, error = message) }
    }

    companion object {
        /**
         * The server requires an explicit window on the cash-movement read, so
         * the screen commits to one rather than pretending to show everything.
         */
        const val WINDOW_DAYS = 90
    }
}
