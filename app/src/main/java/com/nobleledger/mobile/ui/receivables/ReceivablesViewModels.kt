package com.nobleledger.mobile.ui.receivables

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.ArTransaction
import com.nobleledger.mobile.data.model.ArTransactionDetail
import com.nobleledger.mobile.data.model.CreateArTransactionRequest
import com.nobleledger.mobile.data.model.UpdateArAmountReceivedRequest
import com.nobleledger.mobile.data.repository.ReceivablesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class ReceivableFilterTab(val label: String) {
    All("All"), Open("Open"), Overdue("Overdue"), Closed("Closed"),
}

// ═══════════════════════════════════════════════════════════════════════════
// List
// ═══════════════════════════════════════════════════════════════════════════

data class ReceivablesListUiState(
    val transactions: List<ArTransaction> = emptyList(),
    val overdue: List<ArTransaction> = emptyList(),
    val filter: ReceivableFilterTab = ReceivableFilterTab.All,
    val isLoading: Boolean = false,
    val error: String? = null,
) {
    val filtered: List<ArTransaction>
        get() = when (filter) {
            ReceivableFilterTab.All -> transactions
            ReceivableFilterTab.Open -> transactions.filter {
                val s = it.status?.uppercase(); s == "OPEN" || s == "PARTIAL"
            }
            ReceivableFilterTab.Overdue -> overdue
            ReceivableFilterTab.Closed -> transactions.filter { it.status?.uppercase() == "CLOSED" }
        }
}

@HiltViewModel
class ReceivablesListViewModel @Inject constructor(
    private val repo: ReceivablesRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(ReceivablesListUiState())
    val ui: StateFlow<ReceivablesListUiState> = _ui.asStateFlow()

    init { refresh() }

    fun refresh() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                _ui.update { it.copy(transactions = repo.list(), isLoading = false) }
                if (_ui.value.filter == ReceivableFilterTab.Overdue) loadOverdue()
            } catch (t: Throwable) {
                _ui.update { it.copy(isLoading = false, error = t.localizedMessage) }
            }
        }
    }

    fun setFilter(tab: ReceivableFilterTab) {
        _ui.update { it.copy(filter = tab) }
        if (tab == ReceivableFilterTab.Overdue) loadOverdue()
    }

    private fun loadOverdue() {
        viewModelScope.launch {
            runCatching { repo.overdue() }.onSuccess { list ->
                _ui.update { it.copy(overdue = list) }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════
// Detail
// ═══════════════════════════════════════════════════════════════════════════

data class ReceivableDetailUiState(
    val transaction: ArTransaction? = null,
    val details: List<ArTransactionDetail> = emptyList(),
    val isLoadingDetails: Boolean = false,
    val error: String? = null,
    val deleted: Boolean = false,
)

@HiltViewModel
class ReceivableDetailViewModel @Inject constructor(
    private val repo: ReceivablesRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(ReceivableDetailUiState())
    val ui: StateFlow<ReceivableDetailUiState> = _ui.asStateFlow()

    fun load(transaction: ArTransaction) {
        _ui.update { it.copy(transaction = transaction, isLoadingDetails = true, error = null) }
        viewModelScope.launch {
            val details = runCatching { repo.details(transaction.id) }.getOrDefault(emptyList())
            _ui.update { it.copy(details = details, isLoadingDetails = false) }
        }
    }

    fun delete() {
        val t = _ui.value.transaction ?: return
        viewModelScope.launch {
            try {
                repo.delete(t.id)
                _ui.update { it.copy(deleted = true) }
            } catch (e: Throwable) {
                _ui.update { it.copy(error = e.localizedMessage) }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════
// Record Payment
// ═══════════════════════════════════════════════════════════════════════════

data class RecordReceiptUiState(
    val amount: String = "",
    val datePaid: LocalDate = LocalDate.now(),
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val submitted: Boolean = false,
)

@HiltViewModel
class RecordReceiptViewModel @Inject constructor(
    private val repo: ReceivablesRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(RecordReceiptUiState())
    val ui: StateFlow<RecordReceiptUiState> = _ui.asStateFlow()

    fun setAmount(v: String) { _ui.update { it.copy(amount = v) } }
    fun setDatePaid(d: LocalDate) { _ui.update { it.copy(datePaid = d) } }

    fun submit(transaction: ArTransaction) {
        val st = _ui.value
        val delta = st.amount.toDoubleOrNull() ?: return
        if (st.isSubmitting) return
        _ui.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            val total = (transaction.amountReceived ?: 0.0) + delta
            val body = UpdateArAmountReceivedRequest(
                id = transaction.id,
                amountReceived = total,
                datePaid = st.datePaid.toString(),
                updateUser = "MOBILE",
            )
            try {
                repo.updateAmountReceived(body)
                _ui.update { it.copy(isSubmitting = false, submitted = true) }
            } catch (t: Throwable) {
                _ui.update { it.copy(isSubmitting = false, error = t.localizedMessage) }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════
// Create
// ═══════════════════════════════════════════════════════════════════════════

data class CreateReceivableUiState(
    val customerId: String = "",
    val description: String = "",
    val reference: String = "",
    val receiptNo: String = "",
    val amount: String = "",
    val transactionDate: LocalDate = LocalDate.now(),
    val dueDate: LocalDate = LocalDate.now(),
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val created: Boolean = false,
)

@HiltViewModel
class CreateReceivableViewModel @Inject constructor(
    private val repo: ReceivablesRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(CreateReceivableUiState())
    val ui: StateFlow<CreateReceivableUiState> = _ui.asStateFlow()

    fun setCustomerId(v: String) { _ui.update { it.copy(customerId = v) } }
    fun setDescription(v: String) { _ui.update { it.copy(description = v) } }
    fun setReference(v: String) { _ui.update { it.copy(reference = v) } }
    fun setReceiptNo(v: String) { _ui.update { it.copy(receiptNo = v) } }
    fun setAmount(v: String) { _ui.update { it.copy(amount = v) } }
    fun setTransactionDate(d: LocalDate) { _ui.update { it.copy(transactionDate = d) } }
    fun setDueDate(d: LocalDate) { _ui.update { it.copy(dueDate = d) } }

    fun submit() {
        val st = _ui.value
        val amountValue = st.amount.toDoubleOrNull() ?: return
        if (st.customerId.isBlank() || st.isSubmitting) return
        _ui.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            val body = CreateArTransactionRequest(
                customerId = st.customerId,
                status = "OPEN",
                transactionDate = st.transactionDate.toString(),
                dueDate = st.dueDate.toString(),
                receiptNo = st.receiptNo.ifBlank { null },
                reference = st.reference.ifBlank { null },
                description = st.description.ifBlank { null },
                amount = amountValue,
                createDate = LocalDate.now().toString(),
                createUser = "MOBILE",
            )
            try {
                repo.create(body)
                _ui.update { it.copy(isSubmitting = false, created = true) }
            } catch (t: Throwable) {
                _ui.update { it.copy(isSubmitting = false, error = t.localizedMessage) }
            }
        }
    }
}
