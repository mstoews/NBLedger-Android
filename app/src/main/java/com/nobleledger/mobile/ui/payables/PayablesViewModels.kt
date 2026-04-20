package com.nobleledger.mobile.ui.payables

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.CreatePaymentRequest
import com.nobleledger.mobile.data.model.Payment
import com.nobleledger.mobile.data.model.PaymentDetail
import com.nobleledger.mobile.data.model.PaymentEvent
import com.nobleledger.mobile.data.model.PaymentTxnDetail
import com.nobleledger.mobile.data.model.UpdatePaymentRequest
import com.nobleledger.mobile.data.model.Vendor
import com.nobleledger.mobile.data.repository.PayablesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class PayableFilterTab(val label: String) {
    All("All"), Open("Open"), Paid("Paid"), Closed("Closed"),
}

// ═══════════════════════════════════════════════════════════════════════════
// List
// ═══════════════════════════════════════════════════════════════════════════

data class PayablesListUiState(
    val payments: List<Payment> = emptyList(),
    val filter: PayableFilterTab = PayableFilterTab.All,
    val isLoading: Boolean = false,
    val error: String? = null,
) {
    val filtered: List<Payment>
        get() = when (filter) {
            PayableFilterTab.All -> payments
            PayableFilterTab.Open -> payments.filter { it.status?.uppercase() == "OPEN" }
            PayableFilterTab.Paid -> payments.filter { it.status?.uppercase() == "PAID" }
            PayableFilterTab.Closed -> payments.filter { it.status?.uppercase() == "CLOSED" }
        }
}

@HiltViewModel
class PayablesListViewModel @Inject constructor(
    private val repo: PayablesRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(PayablesListUiState())
    val ui: StateFlow<PayablesListUiState> = _ui.asStateFlow()

    init { refresh() }

    fun refresh() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                _ui.update { it.copy(payments = repo.list(), isLoading = false) }
            } catch (t: Throwable) {
                _ui.update { it.copy(isLoading = false, error = t.localizedMessage) }
            }
        }
    }

    fun setFilter(tab: PayableFilterTab) { _ui.update { it.copy(filter = tab) } }
}

// ═══════════════════════════════════════════════════════════════════════════
// Detail
// ═══════════════════════════════════════════════════════════════════════════

data class PayableDetailUiState(
    val payment: Payment? = null,
    val details: List<PaymentDetail> = emptyList(),
    val txnDetails: List<PaymentTxnDetail> = emptyList(),
    val events: List<PaymentEvent> = emptyList(),
    val isLoadingDetails: Boolean = false,
    val error: String? = null,
    val deleted: Boolean = false,
)

@HiltViewModel
class PayableDetailViewModel @Inject constructor(
    private val repo: PayablesRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(PayableDetailUiState())
    val ui: StateFlow<PayableDetailUiState> = _ui.asStateFlow()

    fun load(payment: Payment) {
        _ui.update { it.copy(payment = payment, isLoadingDetails = true, error = null) }
        viewModelScope.launch {
            val details = runCatching { repo.details(payment.transactionId) }.getOrDefault(emptyList())
            val txn = runCatching { repo.txnDetails(payment.transactionId) }.getOrDefault(emptyList())
            val events = runCatching { repo.events(payment.transactionId) }.getOrDefault(emptyList())
            _ui.update {
                it.copy(details = details, txnDetails = txn, events = events, isLoadingDetails = false)
            }
        }
    }

    fun delete() {
        val p = _ui.value.payment ?: return
        viewModelScope.launch {
            try {
                repo.delete(p.transactionId)
                _ui.update { it.copy(deleted = true) }
            } catch (t: Throwable) {
                _ui.update { it.copy(error = t.localizedMessage) }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════
// Record Payment
// ═══════════════════════════════════════════════════════════════════════════

data class RecordPaymentUiState(
    val amount: String = "",
    val datePaid: LocalDate = LocalDate.now(),
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val submitted: Boolean = false,
)

@HiltViewModel
class RecordPaymentViewModel @Inject constructor(
    private val repo: PayablesRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(RecordPaymentUiState())
    val ui: StateFlow<RecordPaymentUiState> = _ui.asStateFlow()

    fun setAmount(v: String) { _ui.update { it.copy(amount = v) } }
    fun setDatePaid(d: LocalDate) { _ui.update { it.copy(datePaid = d) } }

    fun submit(payment: Payment) {
        val st = _ui.value
        val delta = st.amount.toDoubleOrNull() ?: return
        if (st.isSubmitting) return
        _ui.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            val totalPaid = (payment.amountPaid ?: 0.0) + delta
            val body = UpdatePaymentRequest(
                transactionId = payment.transactionId,
                amountPaid = totalPaid,
                datePaid = st.datePaid.toString(),
                updateDate = LocalDate.now().toString(),
                updateUser = "MOBILE",
            )
            try {
                repo.update(body)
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

data class CreatePayableUiState(
    val invoiceId: String = "",
    val description: String = "",
    val reference: String = "",
    val orderNo: String = "",
    val amount: String = "",
    val transactionDate: LocalDate = LocalDate.now(),
    val dueDate: LocalDate = LocalDate.now(),
    val vendors: List<Vendor> = emptyList(),
    val selectedVendor: Vendor? = null,
    val vendorSearch: String = "",
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val created: Boolean = false,
) {
    val filteredVendors: List<Vendor>
        get() = if (vendorSearch.isBlank()) vendors
        else vendors.filter { it.displayName.contains(vendorSearch, ignoreCase = true) }
}

@HiltViewModel
class CreatePayableViewModel @Inject constructor(
    private val repo: PayablesRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(CreatePayableUiState())
    val ui: StateFlow<CreatePayableUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { repo.vendors() }.onSuccess { list ->
                _ui.update { it.copy(vendors = list) }
            }
        }
    }

    fun setInvoiceId(v: String) { _ui.update { it.copy(invoiceId = v) } }
    fun setDescription(v: String) { _ui.update { it.copy(description = v) } }
    fun setReference(v: String) { _ui.update { it.copy(reference = v) } }
    fun setOrderNo(v: String) { _ui.update { it.copy(orderNo = v) } }
    fun setAmount(v: String) { _ui.update { it.copy(amount = v) } }
    fun setTransactionDate(d: LocalDate) { _ui.update { it.copy(transactionDate = d) } }
    fun setDueDate(d: LocalDate) { _ui.update { it.copy(dueDate = d) } }
    fun setVendorSearch(v: String) { _ui.update { it.copy(vendorSearch = v) } }
    fun selectVendor(v: Vendor?) { _ui.update { it.copy(selectedVendor = v) } }

    fun submit() {
        val st = _ui.value
        val vendor = st.selectedVendor ?: return
        val amountValue = st.amount.toDoubleOrNull() ?: return
        if (st.isSubmitting) return
        _ui.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            val body = CreatePaymentRequest(
                status = "OPEN",
                vendorId = vendor.partyId,
                invoiceId = st.invoiceId.ifBlank { null },
                description = st.description.ifBlank { null },
                amount = amountValue,
                transactionDate = st.transactionDate.toString(),
                dueDate = st.dueDate.toString(),
                orderNo = st.orderNo.ifBlank { null },
                reference = st.reference.ifBlank { null },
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
