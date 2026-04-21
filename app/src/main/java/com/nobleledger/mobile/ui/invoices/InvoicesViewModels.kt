package com.nobleledger.mobile.ui.invoices

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.CreatePaymentRequest
import com.nobleledger.mobile.data.model.InvoiceExtraction
import com.nobleledger.mobile.data.model.Payment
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

enum class InvoicesTab(val label: String) {
    Capture("Capture"), Confirm("Confirm"), Manual("Manual"), Payments("Payments"),
}

// ═══════════════════════════════════════════════════════════════════════════
// Capture / Confirm flow
// ═══════════════════════════════════════════════════════════════════════════

data class CaptureUiState(
    val tab: InvoicesTab = InvoicesTab.Capture,
    val bitmap: Bitmap? = null,
    val base64Jpeg: String? = null,
    val isAnalyzing: Boolean = false,
    val extraction: InvoiceExtraction? = null,
    val vendors: List<Vendor> = emptyList(),
    val selectedVendor: Vendor? = null,
    val vendorSearch: String = "",
    val invoiceNumber: String = "",
    val amount: String = "",
    val description: String = "",
    val invoiceDate: LocalDate = LocalDate.now(),
    val dueDate: LocalDate = LocalDate.now(),
    val errorMessage: String? = null,
    val successMessage: String? = null,
) {
    val filteredVendors: List<Vendor>
        get() = if (vendorSearch.isBlank()) vendors
        else vendors.filter { it.displayName.contains(vendorSearch, ignoreCase = true) }
}

@HiltViewModel
class CaptureInvoiceViewModel @Inject constructor(
    private val repo: PayablesRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(CaptureUiState())
    val ui: StateFlow<CaptureUiState> = _ui.asStateFlow()

    init { loadVendors() }

    fun setTab(tab: InvoicesTab) { _ui.update { it.copy(tab = tab) } }

    fun setImage(bitmap: Bitmap, base64Jpeg: String) {
        _ui.update {
            it.copy(
                bitmap = bitmap,
                base64Jpeg = base64Jpeg,
                extraction = null,
                errorMessage = null,
                successMessage = null,
            )
        }
    }

    fun clearImage() {
        _ui.update {
            it.copy(
                bitmap = null,
                base64Jpeg = null,
                extraction = null,
                invoiceNumber = "",
                amount = "",
                description = "",
                invoiceDate = LocalDate.now(),
                dueDate = LocalDate.now(),
                selectedVendor = null,
                errorMessage = null,
                successMessage = null,
            )
        }
    }

    fun setInvoiceNumber(v: String) { _ui.update { it.copy(invoiceNumber = v) } }
    fun setAmount(v: String) { _ui.update { it.copy(amount = v) } }
    fun setDescription(v: String) { _ui.update { it.copy(description = v) } }
    fun setInvoiceDate(d: LocalDate) { _ui.update { it.copy(invoiceDate = d) } }
    fun setDueDate(d: LocalDate) { _ui.update { it.copy(dueDate = d) } }
    fun setVendorSearch(v: String) { _ui.update { it.copy(vendorSearch = v) } }
    fun selectVendor(v: Vendor?) { _ui.update { it.copy(selectedVendor = v) } }

    fun analyze() {
        val base64 = _ui.value.base64Jpeg ?: return
        if (_ui.value.isAnalyzing) return
        _ui.update { it.copy(isAnalyzing = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val result = repo.analyzeInvoice(base64)
                _ui.update { it.copy(isAnalyzing = false, extraction = result) }
                prefillFrom(result)
            } catch (t: Throwable) {
                _ui.update {
                    it.copy(isAnalyzing = false, errorMessage = t.localizedMessage)
                }
            }
        }
    }

    private fun prefillFrom(extraction: InvoiceExtraction) {
        _ui.update { st ->
            st.copy(
                invoiceNumber = extraction.invoiceNumber ?: st.invoiceNumber,
                amount = extraction.amount?.let { "%.2f".format(it) } ?: st.amount,
                description = extraction.description ?: st.description,
                invoiceDate = extraction.date?.let { parseIsoDate(it) } ?: st.invoiceDate,
                dueDate = extraction.dueDate?.let { parseIsoDate(it) } ?: st.dueDate,
                selectedVendor = extraction.vendorName?.let { name ->
                    st.vendors.firstOrNull { it.displayName.contains(name, ignoreCase = true) }
                } ?: st.selectedVendor,
            )
        }
    }

    fun submit() {
        val st = _ui.value
        val vendor = st.selectedVendor ?: return
        val amountValue = st.amount.toDoubleOrNull() ?: return
        viewModelScope.launch {
            val today = LocalDate.now().toString()
            try {
                repo.create(
                    CreatePaymentRequest(
                        status = "OPEN",
                        vendorId = vendor.partyId,
                        invoiceId = st.invoiceNumber.ifBlank { null },
                        description = st.description.ifBlank { null },
                        amount = amountValue,
                        transactionDate = st.invoiceDate.toString(),
                        dueDate = st.dueDate.toString(),
                        reference = st.invoiceNumber.ifBlank { null },
                        createDate = today,
                        createUser = "MOBILE",
                    )
                )
                _ui.update {
                    it.copy(
                        successMessage = "Invoice created successfully.",
                        bitmap = null,
                        base64Jpeg = null,
                        extraction = null,
                        invoiceNumber = "",
                        amount = "",
                        description = "",
                        invoiceDate = LocalDate.now(),
                        dueDate = LocalDate.now(),
                        selectedVendor = null,
                        tab = InvoicesTab.Capture,
                    )
                }
            } catch (t: Throwable) {
                _ui.update { it.copy(errorMessage = t.localizedMessage) }
            }
        }
    }

    private fun loadVendors() {
        viewModelScope.launch {
            runCatching { repo.vendors() }.onSuccess { list ->
                _ui.update { it.copy(vendors = list) }
            }
        }
    }
}

private fun parseIsoDate(s: String): LocalDate? =
    runCatching { LocalDate.parse(s) }.getOrNull()

// ═══════════════════════════════════════════════════════════════════════════
// Manual entry (separate form, creates a Payment)
// ═══════════════════════════════════════════════════════════════════════════

data class ManualInvoiceUiState(
    val invoiceNumber: String = "",
    val amount: String = "",
    val description: String = "",
    val invoiceDate: LocalDate = LocalDate.now(),
    val dueDate: LocalDate = LocalDate.now(),
    val vendors: List<Vendor> = emptyList(),
    val selectedVendor: Vendor? = null,
    val vendorSearch: String = "",
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val success: String? = null,
) {
    val filteredVendors: List<Vendor>
        get() = if (vendorSearch.isBlank()) vendors
        else vendors.filter { it.displayName.contains(vendorSearch, ignoreCase = true) }
}

@HiltViewModel
class ManualInvoiceViewModel @Inject constructor(
    private val repo: PayablesRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(ManualInvoiceUiState())
    val ui: StateFlow<ManualInvoiceUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { repo.vendors() }.onSuccess { list ->
                _ui.update { it.copy(vendors = list) }
            }
        }
    }

    fun setInvoiceNumber(v: String) { _ui.update { it.copy(invoiceNumber = v) } }
    fun setAmount(v: String) { _ui.update { it.copy(amount = v) } }
    fun setDescription(v: String) { _ui.update { it.copy(description = v) } }
    fun setInvoiceDate(d: LocalDate) { _ui.update { it.copy(invoiceDate = d) } }
    fun setDueDate(d: LocalDate) { _ui.update { it.copy(dueDate = d) } }
    fun setVendorSearch(v: String) { _ui.update { it.copy(vendorSearch = v) } }
    fun selectVendor(v: Vendor?) { _ui.update { it.copy(selectedVendor = v) } }

    fun submit() {
        val st = _ui.value
        val vendor = st.selectedVendor ?: return
        val amountValue = st.amount.toDoubleOrNull() ?: return
        if (st.isSubmitting) return
        _ui.update { it.copy(isSubmitting = true, error = null, success = null) }
        viewModelScope.launch {
            val today = LocalDate.now().toString()
            try {
                repo.create(
                    CreatePaymentRequest(
                        status = "OPEN",
                        vendorId = vendor.partyId,
                        invoiceId = st.invoiceNumber.ifBlank { null },
                        description = st.description.ifBlank { null },
                        amount = amountValue,
                        transactionDate = st.invoiceDate.toString(),
                        dueDate = st.dueDate.toString(),
                        reference = st.invoiceNumber.ifBlank { null },
                        createDate = today,
                        createUser = "MOBILE",
                    )
                )
                _ui.update {
                    it.copy(
                        isSubmitting = false,
                        success = "Invoice submitted successfully.",
                        invoiceNumber = "",
                        amount = "",
                        description = "",
                        invoiceDate = LocalDate.now(),
                        dueDate = LocalDate.now(),
                        selectedVendor = null,
                    )
                }
            } catch (t: Throwable) {
                _ui.update { it.copy(isSubmitting = false, error = t.localizedMessage) }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════
// Payments list
// ═══════════════════════════════════════════════════════════════════════════

data class PaymentsListUiState(
    val payments: List<Payment> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class InvoicePaymentsViewModel @Inject constructor(
    private val repo: PayablesRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(PaymentsListUiState())
    val ui: StateFlow<PaymentsListUiState> = _ui.asStateFlow()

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
}
