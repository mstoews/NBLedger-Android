package com.nobleledger.mobile.ui.signoff

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.ApprovalHistory
import com.nobleledger.mobile.data.model.BillPayment
import com.nobleledger.mobile.data.model.BillPaymentSchedule
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.LedgerRepository
import com.nobleledger.mobile.data.repository.PayablesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BillDetailUiState(
    val approvalStatus: String = "",
    val history: ApprovalHistory? = null,
    val isLoadingHistory: Boolean = false,
    val payments: List<BillPayment> = emptyList(),
    val schedules: List<BillPaymentSchedule> = emptyList(),
    val isLoadingPayments: Boolean = false,
    val isSubmitting: Boolean = false,
    val submittingTarget: String? = null,
    val error: String? = null,
)

@HiltViewModel
class BillDetailViewModel @Inject constructor(
    private val payables: PayablesRepository,
    private val ledger: LedgerRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(BillDetailUiState())
    val ui: StateFlow<BillDetailUiState> = _ui.asStateFlow()

    private var journalId: Int = 0

    fun start(journalId: Int, approvalStatus: String) {
        if (this.journalId == journalId && _ui.value.approvalStatus.isNotEmpty()) return
        this.journalId = journalId
        _ui.update { it.copy(approvalStatus = approvalStatus) }
        loadHistory()
        loadPayments()
    }

    private fun loadHistory() {
        _ui.update { it.copy(isLoadingHistory = true) }
        viewModelScope.launch {
            val history = runCatching { ledger.approvalHistory(journalId) }.getOrNull()
            _ui.update { it.copy(history = history, isLoadingHistory = false) }
        }
    }

    private fun loadPayments() {
        _ui.update { it.copy(isLoadingPayments = true) }
        viewModelScope.launch {
            val payments = runCatching { payables.billPayments(journalId) }.getOrDefault(emptyList())
            val schedules = runCatching { payables.billPaymentSchedules(journalId) }.getOrDefault(emptyList())
            _ui.update {
                it.copy(payments = payments, schedules = schedules, isLoadingPayments = false)
            }
        }
    }

    /**
     * Applies an approval transition. The server is the authority — it enforces
     * role permissions and forbids self-sign-off — so a refusal here is
     * reported as-is rather than pre-empted by client-side rules.
     */
    fun applyTransition(target: String, onUpdated: () -> Unit) {
        if (_ui.value.isSubmitting) return
        _ui.update { it.copy(isSubmitting = true, submittingTarget = target, error = null) }
        viewModelScope.launch {
            runCatching { payables.updateBillApproval(journalId, target) }
                .onSuccess { response ->
                    _ui.update {
                        it.copy(
                            approvalStatus = response.approvalStatus,
                            isSubmitting = false,
                            submittingTarget = null,
                        )
                    }
                    loadHistory()
                    onUpdated()
                }
                .onFailure { error ->
                    _ui.update {
                        it.copy(
                            isSubmitting = false,
                            submittingTarget = null,
                            error = error.userMessage(),
                        )
                    }
                }
        }
    }
}
