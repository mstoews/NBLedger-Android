package com.nobleledger.mobile.ui.receivables

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.ArTransaction
import com.nobleledger.mobile.data.model.ArTransactionDetail
import com.nobleledger.mobile.data.model.CreateArTransactionRequest
import com.nobleledger.mobile.data.model.UpdateArAmountReceivedRequest
import com.nobleledger.mobile.data.remote.NobleApiException
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.ReceivablesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject

enum class ARFilterTab(val label: String) {
    Open("Open"),
    Overdue("Overdue"),
    Paid("Paid"),
    All("All"),
}

data class ReceivablesUiState(
    val transactions: List<ArTransaction> = emptyList(),
    /** From the dedicated server route: the date comparison is server-side. */
    val overdueTransactions: List<ArTransaction> = emptyList(),
    val customerNames: Map<String, String> = emptyMap(),
    val filter: ARFilterTab = ARFilterTab.Open,
    val isLoading: Boolean = false,
    val error: String? = null,
    val details: List<ArTransactionDetail> = emptyList(),
    val isLoadingDetails: Boolean = false,
    val isSubmitting: Boolean = false,
    val formError: String? = null,
    val isConflict: Boolean = false,
) {
    val openTransactions: List<ArTransaction>
        get() = transactions.filter {
            val status = it.status?.uppercase().orEmpty()
            status == "OPEN" || status == "PARTIAL"
        }

    val filtered: List<ArTransaction>
        get() = when (filter) {
            ARFilterTab.All -> transactions
            ARFilterTab.Open -> openTransactions
            ARFilterTab.Overdue -> overdueTransactions
            ARFilterTab.Paid -> transactions.filter { it.status?.uppercase() == "CLOSED" }
        }

    val outstandingTotal: Double get() = openTransactions.sumOf { it.remainingBalance }

    fun customerName(transaction: ArTransaction): String? =
        transaction.customerId?.let { customerNames[it] }
}

/** Days past due, or null when not overdue. */
fun pastDueDays(dueDate: String?): Int? {
    val due = com.nobleledger.mobile.util.parseServerDate(dueDate) ?: return null
    val days = ChronoUnit.DAYS.between(due, LocalDate.now()).toInt()
    return if (days > 0) days else null
}

fun isPastDue(dueDate: String?): Boolean = (pastDueDays(dueDate) ?: 0) > 0

@HiltViewModel
class ReceivablesViewModel @Inject constructor(
    private val receivables: ReceivablesRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(ReceivablesUiState())
    val ui: StateFlow<ReceivablesUiState> = _ui.asStateFlow()

    init {
        refresh()
    }

    fun setFilter(tab: ARFilterTab) = _ui.update { it.copy(filter = tab) }
    fun clearFormError() = _ui.update { it.copy(formError = null, isConflict = false) }

    fun refresh() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching { receivables.transactions() }
                .onSuccess { list -> _ui.update { it.copy(transactions = list) } }
                .onFailure { error -> _ui.update { it.copy(error = error.userMessage()) } }

            // The overdue count feeds the header chip, so it always loads.
            _ui.update {
                it.copy(
                    overdueTransactions = runCatching { receivables.overdueTransactions() }
                        .getOrDefault(emptyList()),
                )
            }

            runCatching { receivables.customers() }.getOrNull()?.let { customers ->
                _ui.update { state ->
                    state.copy(customerNames = customers.associate { it.customerId to it.customerName })
                }
            }

            _ui.update { it.copy(isLoading = false) }
        }
    }

    fun loadDetails(transactionId: String) {
        _ui.update { it.copy(isLoadingDetails = true, details = emptyList()) }
        viewModelScope.launch {
            val details = runCatching { receivables.details(transactionId) }.getOrDefault(emptyList())
            _ui.update { it.copy(details = details, isLoadingDetails = false) }
        }
    }

    /**
     * Records a receipt against an invoice. The server takes the NEW running
     * total, not the increment, which is why the OCC token matters most here:
     * the total is computed from the amount this client last read, so a
     * concurrent receipt must not be overwritten with a stale sum.
     */
    fun recordPayment(
        transaction: ArTransaction,
        amount: Double,
        datePaid: LocalDate,
        onDone: () -> Unit,
    ) = submit(onDone) {
        receivables.updateAmountReceived(
            UpdateArAmountReceivedRequest(
                id = transaction.id,
                amountReceived = (transaction.amountReceived ?: 0.0) + amount,
                datePaid = datePaid.toString(),
                updateUser = MOBILE_USER,
                expectedUpdatedAt = transaction.updatedAt.orEmpty(),
            )
        )
    }

    fun create(form: ReceivableForm, onDone: () -> Unit) = submit(onDone) {
        receivables.create(
            CreateArTransactionRequest(
                customerId = form.customerId,
                status = "OPEN",
                transactionDate = form.transactionDate.toString(),
                dueDate = form.dueDate.toString(),
                receiptNo = form.receiptNo.ifBlank { null },
                reference = form.reference.ifBlank { null },
                description = form.description.ifBlank { null },
                amount = form.amount.toDoubleOrNull(),
                createDate = LocalDate.now().toString(),
                createUser = MOBILE_USER,
            )
        )
    }

    fun delete(transaction: ArTransaction, onDone: () -> Unit) = submit(onDone) {
        receivables.delete(transaction.id)
    }

    private fun submit(onDone: () -> Unit, block: suspend () -> Unit) {
        if (_ui.value.isSubmitting) return
        _ui.update { it.copy(isSubmitting = true, formError = null, isConflict = false) }
        viewModelScope.launch {
            runCatching { block() }
                .onSuccess {
                    _ui.update { it.copy(isSubmitting = false) }
                    refresh()
                    onDone()
                }
                .onFailure { error ->
                    _ui.update {
                        it.copy(
                            isSubmitting = false,
                            formError = error.userMessage(),
                            isConflict = error is NobleApiException.Conflict,
                        )
                    }
                }
        }
    }

    companion object {
        const val MOBILE_USER = "MOBILE"
    }
}

data class ReceivableForm(
    val customerId: String = "",
    val description: String = "",
    val reference: String = "",
    val receiptNo: String = "",
    val amount: String = "",
    val transactionDate: LocalDate = LocalDate.now(),
    val dueDate: LocalDate = LocalDate.now(),
) {
    val isValid: Boolean
        get() = customerId.isNotBlank() && amount.toDoubleOrNull() != null
}
