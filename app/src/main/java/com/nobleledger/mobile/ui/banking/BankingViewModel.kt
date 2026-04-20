package com.nobleledger.mobile.ui.banking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.BankAccount
import com.nobleledger.mobile.data.model.BankTransaction
import com.nobleledger.mobile.data.repository.BankRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BankingUiState(
    val accounts: List<BankAccount> = emptyList(),
    val transactions: List<BankTransaction> = emptyList(),
    val selectedAccountId: String? = null,
    val isLoadingAccounts: Boolean = false,
    val isLoadingTransactions: Boolean = false,
    val error: String? = null,
    val linkToken: String? = null,
    val isCreatingLinkToken: Boolean = false,
) {
    val filteredTransactions: List<BankTransaction>
        get() = selectedAccountId?.let { id ->
            transactions.filter { it.accountId == id }
        } ?: transactions
}

@HiltViewModel
class BankingViewModel @Inject constructor(
    private val bank: BankRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(BankingUiState())
    val ui: StateFlow<BankingUiState> = _ui.asStateFlow()

    init { loadAccounts() }

    fun refresh() {
        loadAccounts()
        loadTransactions()
    }

    fun selectAccount(account: BankAccount) {
        _ui.update { it.copy(selectedAccountId = account.id) }
        loadTransactions()
    }

    private fun loadAccounts() {
        _ui.update { it.copy(isLoadingAccounts = true, error = null) }
        viewModelScope.launch {
            try {
                val accounts = bank.listAccounts()
                _ui.update { st ->
                    val selected = st.selectedAccountId ?: accounts.firstOrNull()?.id
                    st.copy(
                        accounts = accounts,
                        selectedAccountId = selected,
                        isLoadingAccounts = false,
                    )
                }
                if (accounts.isNotEmpty()) loadTransactions()
            } catch (t: Throwable) {
                _ui.update {
                    it.copy(isLoadingAccounts = false, error = t.localizedMessage)
                }
            }
        }
    }

    private fun loadTransactions() {
        _ui.update { it.copy(isLoadingTransactions = true) }
        viewModelScope.launch {
            try {
                val txns = bank.listTransactions()
                _ui.update { it.copy(transactions = txns, isLoadingTransactions = false) }
            } catch (t: Throwable) {
                _ui.update {
                    it.copy(isLoadingTransactions = false, error = t.localizedMessage)
                }
            }
        }
    }

    /**
     * Creates a Plaid link token, which the UI then hands to the Plaid Link SDK.
     * See the PORTING_NOTES for how to wire the Plaid Link launcher; for now
     * the VM just exposes the token for consumption by a stub dialog/button.
     */
    fun beginPlaidLink() {
        if (_ui.value.isCreatingLinkToken) return
        _ui.update { it.copy(isCreatingLinkToken = true, linkToken = null) }
        viewModelScope.launch {
            try {
                val token = bank.createLinkToken()
                _ui.update { it.copy(isCreatingLinkToken = false, linkToken = token) }
            } catch (t: Throwable) {
                _ui.update {
                    it.copy(isCreatingLinkToken = false, error = t.localizedMessage)
                }
            }
        }
    }

    fun exchangePublicToken(publicToken: String) {
        viewModelScope.launch {
            try {
                bank.exchangePublicToken(publicToken)
                _ui.update { it.copy(linkToken = null) }
                loadAccounts()
            } catch (t: Throwable) {
                _ui.update { it.copy(error = t.localizedMessage) }
            }
        }
    }

    fun consumeLinkToken() {
        _ui.update { it.copy(linkToken = null) }
    }
}
