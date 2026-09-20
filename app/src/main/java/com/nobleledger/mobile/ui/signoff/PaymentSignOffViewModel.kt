package com.nobleledger.mobile.ui.signoff

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.AgingBill
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.AuthRepository
import com.nobleledger.mobile.data.repository.LedgerRepository
import com.nobleledger.mobile.data.repository.PayablesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PaymentSignOffUiState(
    val bills: List<AgingBill> = emptyList(),
    val vendorNames: Map<String, String> = emptyMap(),
    val filter: SignOffFilterTab = SignOffFilterTab.Pending,
    val readOnlyRole: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class PaymentSignOffViewModel @Inject constructor(
    private val payables: PayablesRepository,
    private val ledger: LedgerRepository,
    private val auth: AuthRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(PaymentSignOffUiState())
    val ui: StateFlow<PaymentSignOffUiState> = _ui.asStateFlow()

    init {
        refresh()
    }

    fun setFilter(tab: SignOffFilterTab) = _ui.update { it.copy(filter = tab) }

    fun refresh() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val year = ledger.currentFiscalYear()
            runCatching { payables.agingBills(periodYear = year, status = "ALL") }
                .onSuccess { bills -> _ui.update { it.copy(bills = bills) } }
                .onFailure { error -> _ui.update { it.copy(error = error.userMessage()) } }

            _ui.update { it.copy(vendorNames = payables.vendorNames()) }

            runCatching { auth.profile() }.getOrNull()?.let { profile ->
                _ui.update { it.copy(readOnlyRole = profile.isReadOnlyRole) }
            }

            _ui.update { it.copy(isLoading = false) }
        }
    }
}
