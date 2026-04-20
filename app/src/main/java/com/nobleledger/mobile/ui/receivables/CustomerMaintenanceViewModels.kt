package com.nobleledger.mobile.ui.receivables

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.ArCustomer
import com.nobleledger.mobile.data.model.CreateArCustomerRequest
import com.nobleledger.mobile.data.model.UpdateArCustomerRequest
import com.nobleledger.mobile.data.repository.ReceivablesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class CustomerFilterTab(val label: String) {
    All("All"), Active("Active"), Inactive("Inactive"),
}

// ═══ List ═══════════════════════════════════════════════════════════════════

data class CustomerListUiState(
    val customers: List<ArCustomer> = emptyList(),
    val filter: CustomerFilterTab = CustomerFilterTab.All,
    val search: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
) {
    val filtered: List<ArCustomer>
        get() {
            val byFilter = when (filter) {
                CustomerFilterTab.All -> customers
                CustomerFilterTab.Active -> customers.filter { it.customerStatus?.uppercase() == "ACTIVE" }
                CustomerFilterTab.Inactive -> customers.filter { it.customerStatus?.uppercase() != "ACTIVE" }
            }
            if (search.isBlank()) return byFilter
            return byFilter.filter {
                it.customerName.contains(search, true) ||
                    (it.customerShortName.orEmpty()).contains(search, true) ||
                    (it.customerContact.orEmpty()).contains(search, true) ||
                    it.customerId.contains(search, true)
            }
        }
}

@HiltViewModel
class CustomerListViewModel @Inject constructor(
    private val repo: ReceivablesRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(CustomerListUiState())
    val ui: StateFlow<CustomerListUiState> = _ui.asStateFlow()

    init { refresh() }

    fun refresh() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                _ui.update { it.copy(customers = repo.customers(), isLoading = false) }
            } catch (t: Throwable) {
                _ui.update { it.copy(isLoading = false, error = t.localizedMessage) }
            }
        }
    }

    fun setFilter(t: CustomerFilterTab) { _ui.update { it.copy(filter = t) } }
    fun setSearch(s: String) { _ui.update { it.copy(search = s) } }
}

// ═══ Form (create / edit) ══════════════════════════════════════════════════

data class CustomerFormUiState(
    val editingId: String? = null,
    val customerId: String = "",
    val customerName: String = "",
    val shortName: String = "",
    val contact: String = "",
    val phone: String = "",
    val fax: String = "",
    val address1: String = "",
    val address2: String = "",
    val address3: String = "",
    val postalCode: String = "",
    val account: String = "",
    val child: String = "",
    val vatAccount: String = "",
    val vatChild: String = "",
    val arAccount: String = "",
    val arChild: String = "",
    val customerType: String = "",
    val status: String = "ACTIVE",
    val terms: String = "",
    val description: String = "",
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val saved: Boolean = false,
) {
    val isEditing: Boolean get() = editingId != null
}

@HiltViewModel
class CustomerFormViewModel @Inject constructor(
    private val repo: ReceivablesRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(CustomerFormUiState())
    val ui: StateFlow<CustomerFormUiState> = _ui.asStateFlow()

    fun loadForEdit(c: ArCustomer) {
        _ui.value = CustomerFormUiState(
            editingId = c.customerId,
            customerId = c.customerId,
            customerName = c.customerName,
            shortName = c.customerShortName.orEmpty(),
            contact = c.customerContact.orEmpty(),
            phone = c.customerPhone.orEmpty(),
            fax = c.customerFax.orEmpty(),
            address1 = c.customerAddress1.orEmpty(),
            address2 = c.customerAddress2.orEmpty(),
            address3 = c.customerAddress3.orEmpty(),
            postalCode = c.customerPostalCode.orEmpty(),
            account = c.customerAccount?.toLong0().orEmpty(),
            child = c.customerChild?.toLong0().orEmpty(),
            vatAccount = c.customerVatAccount?.toLong0().orEmpty(),
            vatChild = c.customerVatChild?.toLong0().orEmpty(),
            arAccount = c.customerApAccount?.toLong0().orEmpty(),
            arChild = c.customerApChild?.toLong0().orEmpty(),
            customerType = c.customerType.orEmpty(),
            status = c.customerStatus ?: "ACTIVE",
            terms = c.customerTerms?.toLong0().orEmpty(),
            description = c.customerDescription.orEmpty(),
        )
    }

    fun resetForCreate() { _ui.value = CustomerFormUiState() }

    fun update(transform: (CustomerFormUiState) -> CustomerFormUiState) { _ui.update(transform) }

    fun submit() {
        val st = _ui.value
        if (st.customerName.isBlank() || st.isSubmitting) return
        if (!st.isEditing && st.customerId.isBlank()) return
        _ui.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            val today = LocalDate.now().toString()
            try {
                if (!st.isEditing) {
                    repo.createCustomer(
                        CreateArCustomerRequest(
                            customerId = st.customerId,
                            customerName = st.customerName,
                            customerShortName = st.shortName.ifBlank { null },
                            customerAddress1 = st.address1.ifBlank { null },
                            customerAddress2 = st.address2.ifBlank { null },
                            customerAddress3 = st.address3.ifBlank { null },
                            customerPostalCode = st.postalCode.ifBlank { null },
                            customerPhone = st.phone.ifBlank { null },
                            customerFax = st.fax.ifBlank { null },
                            customerAccount = st.account.toDoubleOrNull(),
                            customerChild = st.child.toDoubleOrNull(),
                            customerVatAccount = st.vatAccount.toDoubleOrNull(),
                            customerVatChild = st.vatChild.toDoubleOrNull(),
                            customerApAccount = st.arAccount.toDoubleOrNull(),
                            customerApChild = st.arChild.toDoubleOrNull(),
                            customerDescription = st.description.ifBlank { null },
                            customerContact = st.contact.ifBlank { null },
                            customerType = st.customerType.ifBlank { null },
                            customerStatus = st.status.ifBlank { "ACTIVE" },
                            customerTerms = st.terms.toDoubleOrNull(),
                            createDate = today,
                            createUser = "MOBILE",
                        )
                    )
                } else {
                    repo.updateCustomer(
                        UpdateArCustomerRequest(
                            customerId = st.editingId!!,
                            customerName = st.customerName,
                            customerShortName = st.shortName.ifBlank { null },
                            customerAddress1 = st.address1.ifBlank { null },
                            customerAddress2 = st.address2.ifBlank { null },
                            customerAddress3 = st.address3.ifBlank { null },
                            customerPostalCode = st.postalCode.ifBlank { null },
                            customerPhone = st.phone.ifBlank { null },
                            customerFax = st.fax.ifBlank { null },
                            customerAccount = st.account.toDoubleOrNull(),
                            customerChild = st.child.toDoubleOrNull(),
                            customerVatAccount = st.vatAccount.toDoubleOrNull(),
                            customerVatChild = st.vatChild.toDoubleOrNull(),
                            customerApAccount = st.arAccount.toDoubleOrNull(),
                            customerApChild = st.arChild.toDoubleOrNull(),
                            customerDescription = st.description.ifBlank { null },
                            customerContact = st.contact.ifBlank { null },
                            customerType = st.customerType.ifBlank { null },
                            customerStatus = st.status.ifBlank { null },
                            customerTerms = st.terms.toDoubleOrNull(),
                            updateDate = today,
                            updateUser = "MOBILE",
                        )
                    )
                }
                _ui.update { it.copy(isSubmitting = false, saved = true) }
            } catch (t: Throwable) {
                _ui.update { it.copy(isSubmitting = false, error = t.localizedMessage) }
            }
        }
    }
}

// ═══ Delete ═════════════════════════════════════════════════════════════════

@HiltViewModel
class CustomerDeleteViewModel @Inject constructor(
    private val repo: ReceivablesRepository,
) : ViewModel() {
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    private val _deleted = MutableStateFlow(false)
    val deleted: StateFlow<Boolean> = _deleted.asStateFlow()

    fun delete(id: String) {
        _error.value = null
        viewModelScope.launch {
            try {
                repo.deleteCustomer(id)
                _deleted.value = true
            } catch (t: Throwable) {
                _error.value = t.localizedMessage
            }
        }
    }
}

internal fun Double.toLong0(): String = "%.0f".format(this)
