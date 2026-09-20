package com.nobleledger.mobile.ui.payments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.APPayment
import com.nobleledger.mobile.data.model.CurrentPeriod
import com.nobleledger.mobile.data.model.PaymentApplyLine
import com.nobleledger.mobile.data.model.PaymentTxnLine
import com.nobleledger.mobile.data.model.PostPaymentRequest
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.AuthRepository
import com.nobleledger.mobile.data.repository.LedgerRepository
import com.nobleledger.mobile.data.repository.PaymentsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.abs

data class PaymentConfirmationUiState(
    val payments: List<APPayment> = emptyList(),
    val readOnlyRole: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    // ─── Detail ───────────────────────────────────────────────────────────
    val lines: List<PaymentTxnLine> = emptyList(),
    val applies: List<PaymentApplyLine> = emptyList(),
    val period: CurrentPeriod? = null,
    val isLoadingDetail: Boolean = false,
    val isSubmitting: Boolean = false,
    val detailError: String? = null,
) {
    val totalDebit: Double get() = lines.sumOf { it.debit ?: 0.0 }
    val totalCredit: Double get() = lines.sumOf { it.credit ?: 0.0 }

    /**
     * `post_payment` refuses anything outside 0.001, so say so before the
     * round trip rather than after.
     */
    val isBalanced: Boolean get() = abs(totalDebit - totalCredit) < 0.001

    val canConfirm: Boolean
        get() = !readOnlyRole && !isLoadingDetail && !isSubmitting &&
            lines.isNotEmpty() && isBalanced && period != null
}

/**
 * Confirming AP payments the web has already raised.
 *
 * `post_payment` is the only route that flips `approval_state` to APPROVED,
 * and it writes the journal and closes the settled bills in the same act — so
 * confirming IS posting, and this screen never chooses an account or composes
 * a line.
 */
@HiltViewModel
class PaymentConfirmationViewModel @Inject constructor(
    private val payments: PaymentsRepository,
    private val ledger: LedgerRepository,
    private val auth: AuthRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(PaymentConfirmationUiState())
    val ui: StateFlow<PaymentConfirmationUiState> = _ui.asStateFlow()

    init {
        load()
    }

    fun load() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val to = LocalDate.now()
            runCatching { payments.awaitingConfirmation(to.minusDays(WINDOW_DAYS.toLong()), to) }
                .onSuccess { list -> _ui.update { it.copy(payments = list) } }
                .onFailure { error -> _ui.update { it.copy(error = error.userMessage()) } }

            runCatching { auth.profile() }.getOrNull()?.let { profile ->
                _ui.update { it.copy(readOnlyRole = profile.role?.uppercase() == "READONLY") }
            }

            _ui.update { it.copy(isLoading = false) }
        }
    }

    fun loadDetail(payment: APPayment) {
        _ui.update {
            it.copy(
                isLoadingDetail = true,
                detailError = null,
                lines = emptyList(),
                applies = emptyList(),
            )
        }
        viewModelScope.launch {
            val lines = runCatching { payments.txnLines(payment.id) }.getOrDefault(emptyList())
            val applies = runCatching { payments.applyLines(payment.id) }.getOrDefault(emptyList())
            val period = runCatching { ledger.currentActivePeriod() }.getOrNull()
            _ui.update {
                it.copy(lines = lines, applies = applies, period = period, isLoadingDetail = false)
            }
        }
    }

    fun confirm(payment: APPayment, onConfirmed: () -> Unit) {
        val period = _ui.value.period ?: return
        if (_ui.value.isSubmitting) return
        _ui.update { it.copy(isSubmitting = true, detailError = null) }

        viewModelScope.launch {
            val description = "Payment ${payment.reference ?: payment.id} — ${payment.displayParty}"
            runCatching {
                payments.post(
                    PostPaymentRequest(
                        id = payment.id,
                        period = period.periodId,
                        periodYear = period.periodYear,
                        // The server caps the description at 200 characters.
                        description = description.take(200),
                    )
                )
            }
                .onSuccess {
                    _ui.update { it.copy(isSubmitting = false) }
                    load()
                    onConfirmed()
                }
                .onFailure { error ->
                    _ui.update { it.copy(isSubmitting = false, detailError = error.userMessage()) }
                }
        }
    }

    companion object {
        /** Matches the window the More hub's badge counts. */
        const val WINDOW_DAYS = 90
    }
}
