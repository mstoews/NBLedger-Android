package com.nobleledger.mobile.ui.receivables

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.ArCustomer
import com.nobleledger.mobile.data.model.CreateArCustomerRequest
import com.nobleledger.mobile.data.model.UpdateArCustomerRequest
import com.nobleledger.mobile.data.remote.NobleApiException
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.ReceivablesRepository
import com.nobleledger.mobile.ui.payables.asWholeNumber
import com.nobleledger.mobile.ui.payables.nullIfBlank
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class CustomerFilterTab(val label: String) {
    All("All"),
    Active("Active"),
    Inactive("Inactive"),
}

data class CustomerMaintenanceUiState(
    val customers: List<ArCustomer> = emptyList(),
    val filter: CustomerFilterTab = CustomerFilterTab.All,
    val search: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSubmitting: Boolean = false,
    val formError: String? = null,
    val isConflict: Boolean = false,
) {
    val filtered: List<ArCustomer>
        get() = customers
            .filter { customer ->
                when (filter) {
                    CustomerFilterTab.All -> true
                    CustomerFilterTab.Active -> customer.customerStatus?.uppercase() == "ACTIVE"
                    CustomerFilterTab.Inactive -> customer.customerStatus?.uppercase() != "ACTIVE"
                }
            }
            .filter { customer ->
                if (search.isBlank()) return@filter true
                val needle = search.trim()
                customer.customerName.contains(needle, ignoreCase = true) ||
                    customer.customerShortName.orEmpty().contains(needle, ignoreCase = true) ||
                    customer.customerContact.orEmpty().contains(needle, ignoreCase = true)
            }
}

@HiltViewModel
class CustomerMaintenanceViewModel @Inject constructor(
    private val receivables: ReceivablesRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(CustomerMaintenanceUiState())
    val ui: StateFlow<CustomerMaintenanceUiState> = _ui.asStateFlow()

    init {
        refresh()
    }

    fun setFilter(tab: CustomerFilterTab) = _ui.update { it.copy(filter = tab) }
    fun setSearch(value: String) = _ui.update { it.copy(search = value) }
    fun clearFormError() = _ui.update { it.copy(formError = null, isConflict = false) }

    fun refresh() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching { receivables.customers() }
                .onSuccess { list -> _ui.update { it.copy(customers = list, isLoading = false) } }
                .onFailure { error ->
                    _ui.update { it.copy(isLoading = false, error = error.userMessage()) }
                }
        }
    }

    fun create(form: CustomerForm, onDone: () -> Unit) = submit(onDone) {
        receivables.createCustomer(
            CreateArCustomerRequest(
                customerId = form.customerId,
                customerName = form.name,
                customerShortName = form.shortName.nullIfBlank(),
                customerAddress1 = form.address1.nullIfBlank(),
                customerAddress2 = form.address2.nullIfBlank(),
                customerAddress3 = form.address3.nullIfBlank(),
                customerPostalCode = form.postalCode.nullIfBlank(),
                customerPhone = form.phone.nullIfBlank(),
                customerFax = form.fax.nullIfBlank(),
                customerAccount = form.account.toDoubleOrNull(),
                customerChild = form.child.toDoubleOrNull(),
                customerVatAccount = form.vatAccount.toDoubleOrNull(),
                customerVatChild = form.vatChild.toDoubleOrNull(),
                customerApAccount = form.apAccount.toDoubleOrNull(),
                customerApChild = form.apChild.toDoubleOrNull(),
                customerDescription = form.description.nullIfBlank(),
                customerContact = form.contact.nullIfBlank(),
                customerType = form.type.nullIfBlank(),
                customerStatus = form.status.ifBlank { "ACTIVE" },
                customerTerms = form.terms.toDoubleOrNull(),
                createDate = LocalDate.now().toString(),
                createUser = MOBILE_USER,
            )
        )
    }

    fun update(customer: ArCustomer, form: CustomerForm, onDone: () -> Unit) = submit(onDone) {
        receivables.updateCustomer(
            UpdateArCustomerRequest(
                customerId = customer.customerId,
                customerName = form.name,
                customerShortName = form.shortName.nullIfBlank(),
                customerAddress1 = form.address1.nullIfBlank(),
                customerAddress2 = form.address2.nullIfBlank(),
                customerAddress3 = form.address3.nullIfBlank(),
                customerPostalCode = form.postalCode.nullIfBlank(),
                customerPhone = form.phone.nullIfBlank(),
                customerFax = form.fax.nullIfBlank(),
                customerAccount = form.account.toDoubleOrNull(),
                customerChild = form.child.toDoubleOrNull(),
                customerVatAccount = form.vatAccount.toDoubleOrNull(),
                customerVatChild = form.vatChild.toDoubleOrNull(),
                customerApAccount = form.apAccount.toDoubleOrNull(),
                customerApChild = form.apChild.toDoubleOrNull(),
                customerDescription = form.description.nullIfBlank(),
                customerContact = form.contact.nullIfBlank(),
                customerType = form.type.nullIfBlank(),
                customerStatus = form.status.nullIfBlank(),
                customerTerms = form.terms.toDoubleOrNull(),
                updateDate = LocalDate.now().toString(),
                updateUser = MOBILE_USER,
                // Empty makes the repository re-read the row rather than
                // sending a made-up token.
                expectedUpdatedAt = customer.updatedAt.orEmpty(),
            )
        )
    }

    fun delete(customer: ArCustomer, onDone: () -> Unit) = submit(onDone) {
        receivables.deleteCustomer(customer.customerId)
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

data class CustomerForm(
    val customerId: String = "",
    val name: String = "",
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
    val apAccount: String = "",
    val apChild: String = "",
    val type: String = "",
    val status: String = "ACTIVE",
    val terms: String = "",
    val description: String = "",
) {
    companion object {
        fun from(customer: ArCustomer) = CustomerForm(
            customerId = customer.customerId,
            name = customer.customerName,
            shortName = customer.customerShortName.orEmpty(),
            contact = customer.customerContact.orEmpty(),
            phone = customer.customerPhone.orEmpty(),
            fax = customer.customerFax.orEmpty(),
            address1 = customer.customerAddress1.orEmpty(),
            address2 = customer.customerAddress2.orEmpty(),
            address3 = customer.customerAddress3.orEmpty(),
            postalCode = customer.customerPostalCode.orEmpty(),
            account = customer.customerAccount.asWholeNumber(),
            child = customer.customerChild.asWholeNumber(),
            vatAccount = customer.customerVatAccount.asWholeNumber(),
            vatChild = customer.customerVatChild.asWholeNumber(),
            apAccount = customer.customerApAccount.asWholeNumber(),
            apChild = customer.customerApChild.asWholeNumber(),
            type = customer.customerType.orEmpty(),
            status = customer.customerStatus ?: "ACTIVE",
            terms = customer.customerTerms.asWholeNumber(),
            description = customer.customerDescription.orEmpty(),
        )
    }
}
