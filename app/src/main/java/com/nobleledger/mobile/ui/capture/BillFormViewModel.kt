package com.nobleledger.mobile.ui.capture

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.APVendorRef
import com.nobleledger.mobile.data.model.CreateBillExpenseLine
import com.nobleledger.mobile.data.model.CreateBillRequest
import com.nobleledger.mobile.data.model.FundRef
import com.nobleledger.mobile.data.model.GLAccountRef
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.LedgerRepository
import com.nobleledger.mobile.data.repository.PayablesRepository
import com.nobleledger.mobile.util.toRfc3339Midnight
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class BillFormUiState(
    val invoiceNumber: String = "",
    val amount: String = "",
    val description: String = "",
    val invoiceDate: LocalDate = LocalDate.now(),
    val dueDate: LocalDate = LocalDate.now(),
    val selectedVendor: APVendorRef? = null,
    val selectedFund: FundRef? = null,
    val selectedAccount: GLAccountRef? = null,
    val vendors: List<APVendorRef> = emptyList(),
    val funds: List<FundRef> = emptyList(),
    val accounts: List<GLAccountRef> = emptyList(),
    val isLoadingReferenceData: Boolean = false,
    val referenceDataError: String? = null,
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val savedJournalId: Int? = null,
    val attachedAssetId: String? = null,
    val attachError: String? = null,
) {
    /** Expense accounts eligible for the single expense line. */
    val expenseAccounts: List<GLAccountRef>
        get() = accounts.filter {
            it.acctType?.uppercase() == "EXPENSE" &&
                it.parentAccount != true &&
                (it.status ?: "ACTIVE").uppercase() == "ACTIVE"
        }

    val canSubmit: Boolean
        get() = !isSubmitting &&
            selectedVendor != null &&
            selectedFund != null &&
            selectedAccount != null &&
            invoiceNumber.isNotBlank() &&
            (amount.trim().toDoubleOrNull() ?: 0.0) > 0
}

/**
 * Bill entry, shared by the capture-confirm flow (prefilled from the AI
 * extraction, with the uploaded document attached on save) and the manual
 * entry tab.
 *
 * Save path: `create_bill` with `booked:false` → `header.journal_id` →
 * `attach_bill_asset`. If the attach fails the bill is already saved, so the
 * form keeps the journal id and offers a retry instead of failing silently.
 */
@HiltViewModel
class BillFormViewModel @Inject constructor(
    private val payables: PayablesRepository,
    private val ledger: LedgerRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(BillFormUiState())
    val ui: StateFlow<BillFormUiState> = _ui.asStateFlow()

    private var assetId: String? = null
    private var didApplyPrefill = false

    fun start(assetId: String?, prefill: BillPrefill?) {
        this.assetId = assetId
        loadReferenceData(prefill)
    }

    fun onInvoiceNumber(value: String) = _ui.update { it.copy(invoiceNumber = value, error = null) }
    fun onAmount(value: String) = _ui.update { it.copy(amount = value, error = null) }
    fun onDescription(value: String) = _ui.update { it.copy(description = value) }
    fun onInvoiceDate(value: LocalDate) = _ui.update { it.copy(invoiceDate = value) }
    fun onDueDate(value: LocalDate) = _ui.update { it.copy(dueDate = value) }
    fun onFund(fund: FundRef) = _ui.update { it.copy(selectedFund = fund) }
    fun onAccount(account: GLAccountRef) = _ui.update { it.copy(selectedAccount = account) }

    fun onVendor(vendor: APVendorRef) {
        _ui.update { state ->
            state.copy(
                selectedVendor = vendor,
                selectedAccount = state.selectedAccount ?: vendorDefaultAccount(state, vendor),
            )
        }
    }

    private fun loadReferenceData(prefill: BillPrefill?) {
        val state = _ui.value
        if (state.vendors.isNotEmpty() && state.funds.isNotEmpty() && state.accounts.isNotEmpty()) {
            return
        }
        _ui.update { it.copy(isLoadingReferenceData = true, referenceDataError = null) }

        viewModelScope.launch {
            runCatching {
                Triple(payables.apVendorRefs(), ledger.funds(), ledger.glAccounts())
            }
                .onSuccess { (vendors, funds, accounts) ->
                    _ui.update {
                        it.copy(
                            vendors = vendors,
                            funds = funds,
                            accounts = accounts,
                            isLoadingReferenceData = false,
                        )
                    }
                    applyPrefill(prefill)
                }
                .onFailure { error ->
                    _ui.update {
                        it.copy(
                            isLoadingReferenceData = false,
                            referenceDataError = error.userMessage(),
                        )
                    }
                }
        }
    }

    private fun applyPrefill(prefill: BillPrefill?) {
        if (didApplyPrefill || prefill == null) return
        didApplyPrefill = true

        _ui.update { state ->
            // The extracted vendor name is a hint — preselect a match for the
            // user to confirm, never submit it blindly.
            val vendor = prefill.vendorName?.let { name ->
                state.vendors.firstOrNull {
                    it.displayName.contains(name, ignoreCase = true) ||
                        name.contains(it.displayName, ignoreCase = true)
                }
            }
            state.copy(
                invoiceNumber = prefill.invoiceNumber.orEmpty(),
                amount = prefill.amount.orEmpty(),
                description = prefill.description.orEmpty(),
                invoiceDate = prefill.invoiceDate ?: state.invoiceDate,
                dueDate = prefill.dueDate ?: state.dueDate,
                selectedVendor = vendor,
                selectedAccount = vendor?.let { vendorDefaultAccount(state, it) },
            )
        }
    }

    /**
     * Prefills the expense account from the vendor's default account/child,
     * but only when that exact pair exists in the chart of accounts.
     */
    private fun vendorDefaultAccount(
        state: BillFormUiState,
        vendor: APVendorRef,
    ): GLAccountRef? {
        val account = vendor.account ?: return null
        val child = vendor.child ?: return null
        return state.expenseAccounts.firstOrNull { it.account == account && it.child == child }
    }

    fun save() {
        val state = _ui.value
        val vendor = state.selectedVendor ?: return
        val fund = state.selectedFund ?: return
        val account = state.selectedAccount ?: return
        val amountText = state.amount.trim()
        if ((amountText.toDoubleOrNull() ?: 0.0) <= 0) {
            _ui.update { it.copy(error = "Enter an amount greater than zero.") }
            return
        }

        _ui.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            runCatching {
                payables.createBill(
                    CreateBillRequest(
                        vendorId = vendor.id,
                        invoiceNo = state.invoiceNumber.trim(),
                        transactionDate = state.invoiceDate.toRfc3339Midnight(),
                        dueDate = state.dueDate.toRfc3339Midnight(),
                        description = state.description,
                        expenseLines = listOf(
                            CreateBillExpenseLine(
                                fund = fund.fund,
                                account = account.account,
                                child = account.child,
                                // Money crosses as a string; the server parses
                                // it and requires > 0.
                                amount = amountText,
                                description = state.description,
                            )
                        ),
                        booked = false,
                    )
                )
            }
                .onSuccess { response ->
                    _ui.update {
                        it.copy(isSubmitting = false, savedJournalId = response.header.journalId)
                    }
                    attachDocumentIfNeeded()
                }
                .onFailure { error ->
                    _ui.update { it.copy(isSubmitting = false, error = error.userMessage()) }
                }
        }
    }

    /**
     * Attaches the captured document to the saved bill. Only runs with a
     * journal id the server returned, and only for a confirmed asset.
     */
    fun attachDocumentIfNeeded() {
        val journalId = _ui.value.savedJournalId ?: return
        val asset = assetId ?: return
        if (_ui.value.attachedAssetId != null) return

        _ui.update { it.copy(attachError = null) }
        viewModelScope.launch {
            runCatching { payables.attachBillAsset(journalId, asset) }
                .onSuccess { _ui.update { it.copy(attachedAssetId = asset) } }
                .onFailure { error ->
                    // The asset stays in the receipts listing and can be
                    // re-attached — surface the failure with a retry.
                    _ui.update { it.copy(attachError = error.userMessage()) }
                }
        }
    }

    /**
     * Resets for a new bill. Reference data is kept; the stale prefill is not
     * re-applied to the new blank form.
     */
    fun startNewBill() {
        didApplyPrefill = true
        assetId = null
        _ui.update { state ->
            BillFormUiState(
                vendors = state.vendors,
                funds = state.funds,
                accounts = state.accounts,
            )
        }
    }
}
