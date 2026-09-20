package com.nobleledger.mobile.ui.payables

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.ApVendor
import com.nobleledger.mobile.data.model.CreateApVendorRequest
import com.nobleledger.mobile.data.model.UpdateApVendorRequest
import com.nobleledger.mobile.data.remote.NobleApiException
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.PayablesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class VendorFilterTab(val label: String) {
    All("All"),
    Active("Active"),
    Inactive("Inactive"),
}

data class VendorMaintenanceUiState(
    val vendors: List<ApVendor> = emptyList(),
    val filter: VendorFilterTab = VendorFilterTab.All,
    val search: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSubmitting: Boolean = false,
    val formError: String? = null,
    /**
     * An OCC rejection, kept apart from other errors: it is the one failure
     * with a specific remedy rather than a retry.
     */
    val isConflict: Boolean = false,
) {
    val filtered: List<ApVendor>
        get() = vendors
            .filter { vendor ->
                when (filter) {
                    VendorFilterTab.All -> true
                    VendorFilterTab.Active -> vendor.status?.uppercase() == "ACTIVE"
                    VendorFilterTab.Inactive -> vendor.status?.uppercase() != "ACTIVE"
                }
            }
            .filter { vendor ->
                if (search.isBlank()) return@filter true
                val needle = search.trim()
                vendor.name.contains(needle, ignoreCase = true) ||
                    vendor.shortName.orEmpty().contains(needle, ignoreCase = true) ||
                    vendor.contact.orEmpty().contains(needle, ignoreCase = true)
            }
}

@HiltViewModel
class VendorMaintenanceViewModel @Inject constructor(
    private val payables: PayablesRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(VendorMaintenanceUiState())
    val ui: StateFlow<VendorMaintenanceUiState> = _ui.asStateFlow()

    init {
        refresh()
    }

    fun setFilter(tab: VendorFilterTab) = _ui.update { it.copy(filter = tab) }
    fun setSearch(value: String) = _ui.update { it.copy(search = value) }
    fun clearFormError() = _ui.update { it.copy(formError = null, isConflict = false) }

    fun refresh() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching { payables.apVendors() }
                .onSuccess { vendors -> _ui.update { it.copy(vendors = vendors, isLoading = false) } }
                .onFailure { error ->
                    _ui.update { it.copy(isLoading = false, error = error.userMessage()) }
                }
        }
    }

    fun create(form: VendorForm, onSaved: () -> Unit) = submit(onSaved) {
        payables.createApVendor(
            CreateApVendorRequest(
                name = form.name,
                shortName = form.shortName.nullIfBlank(),
                address1 = form.address1.nullIfBlank(),
                address2 = form.address2.nullIfBlank(),
                address3 = form.address3.nullIfBlank(),
                postalCode = form.postalCode.nullIfBlank(),
                phone = form.phone.nullIfBlank(),
                fax = form.fax.nullIfBlank(),
                account = form.account.toDoubleOrNull(),
                child = form.child.toDoubleOrNull(),
                vatAccount = form.vatAccount.toDoubleOrNull(),
                vatChild = form.vatChild.toDoubleOrNull(),
                apAccount = form.apAccount.toDoubleOrNull(),
                apChild = form.apChild.toDoubleOrNull(),
                description = form.description.nullIfBlank(),
                contact = form.contact.nullIfBlank(),
                type = form.type.nullIfBlank(),
                status = form.status.ifBlank { "ACTIVE" },
                vendorTerms = form.terms.toDoubleOrNull(),
                createDate = LocalDate.now().toString(),
                createUser = MOBILE_USER,
            )
        )
    }

    fun update(vendor: ApVendor, form: VendorForm, onSaved: () -> Unit) = submit(onSaved) {
        payables.updateApVendor(
            UpdateApVendorRequest(
                id = vendor.id,
                name = form.name,
                shortName = form.shortName.nullIfBlank(),
                address1 = form.address1.nullIfBlank(),
                address2 = form.address2.nullIfBlank(),
                address3 = form.address3.nullIfBlank(),
                postalCode = form.postalCode.nullIfBlank(),
                phone = form.phone.nullIfBlank(),
                fax = form.fax.nullIfBlank(),
                account = form.account.toDoubleOrNull(),
                child = form.child.toDoubleOrNull(),
                vatAccount = form.vatAccount.toDoubleOrNull(),
                vatChild = form.vatChild.toDoubleOrNull(),
                apAccount = form.apAccount.toDoubleOrNull(),
                apChild = form.apChild.toDoubleOrNull(),
                description = form.description.nullIfBlank(),
                contact = form.contact.nullIfBlank(),
                type = form.type.nullIfBlank(),
                status = form.status.nullIfBlank(),
                updateDate = LocalDate.now().toString(),
                updateUser = MOBILE_USER,
                // The OCC token from the read that produced this edit. Empty
                // makes the repository re-read the row rather than sending a
                // made-up one.
                expectedUpdatedAt = vendor.updatedAt.orEmpty(),
            )
        )
    }

    fun delete(vendor: ApVendor, onDeleted: () -> Unit) = submit(onDeleted) {
        payables.deleteApVendor(vendor.id)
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

/** The vendor form's editable fields, all as text until submit. */
data class VendorForm(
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
        fun from(vendor: ApVendor) = VendorForm(
            name = vendor.name,
            shortName = vendor.shortName.orEmpty(),
            contact = vendor.contact.orEmpty(),
            phone = vendor.phone.orEmpty(),
            fax = vendor.fax.orEmpty(),
            address1 = vendor.address1.orEmpty(),
            address2 = vendor.address2.orEmpty(),
            address3 = vendor.address3.orEmpty(),
            postalCode = vendor.postalCode.orEmpty(),
            account = vendor.account.asWholeNumber(),
            child = vendor.child.asWholeNumber(),
            vatAccount = vendor.vatAccount.asWholeNumber(),
            vatChild = vendor.vatChild.asWholeNumber(),
            apAccount = vendor.apAccount.asWholeNumber(),
            apChild = vendor.apChild.asWholeNumber(),
            type = vendor.type.orEmpty(),
            status = vendor.status ?: "ACTIVE",
            terms = vendor.vendorTerms.asWholeNumber(),
            description = vendor.description.orEmpty(),
        )
    }
}

internal fun String.nullIfBlank(): String? = trim().takeIf { it.isNotEmpty() }

/** Account codes arrive as doubles but are whole numbers; render them as such. */
internal fun Double?.asWholeNumber(): String = this?.let { "%.0f".format(it) } ?: ""
