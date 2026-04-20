package com.nobleledger.mobile.ui.payables

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.ApVendor
import com.nobleledger.mobile.data.model.CreateApVendorRequest
import com.nobleledger.mobile.data.model.UpdateApVendorRequest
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
    All("All"), Active("Active"), Inactive("Inactive"),
}

// ═══ List ═══════════════════════════════════════════════════════════════════

data class VendorListUiState(
    val vendors: List<ApVendor> = emptyList(),
    val filter: VendorFilterTab = VendorFilterTab.All,
    val search: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
) {
    val filtered: List<ApVendor>
        get() {
            val byFilter = when (filter) {
                VendorFilterTab.All -> vendors
                VendorFilterTab.Active -> vendors.filter { it.status?.uppercase() == "ACTIVE" }
                VendorFilterTab.Inactive -> vendors.filter { it.status?.uppercase() != "ACTIVE" }
            }
            if (search.isBlank()) return byFilter
            return byFilter.filter {
                it.name.contains(search, true) ||
                    (it.shortName.orEmpty()).contains(search, true) ||
                    (it.contact.orEmpty()).contains(search, true)
            }
        }
}

@HiltViewModel
class VendorListViewModel @Inject constructor(
    private val repo: PayablesRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(VendorListUiState())
    val ui: StateFlow<VendorListUiState> = _ui.asStateFlow()

    init { refresh() }

    fun refresh() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                _ui.update { it.copy(vendors = repo.apVendors(), isLoading = false) }
            } catch (t: Throwable) {
                _ui.update { it.copy(isLoading = false, error = t.localizedMessage) }
            }
        }
    }

    fun setFilter(t: VendorFilterTab) { _ui.update { it.copy(filter = t) } }
    fun setSearch(s: String) { _ui.update { it.copy(search = s) } }
}

// ═══ Form (create / edit) ══════════════════════════════════════════════════

data class VendorFormUiState(
    val editingId: String? = null,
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
    val vendorType: String = "",
    val status: String = "ACTIVE",
    val vendorTerms: String = "",
    val description: String = "",
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val saved: Boolean = false,
) {
    val isEditing: Boolean get() = editingId != null
}

@HiltViewModel
class VendorFormViewModel @Inject constructor(
    private val repo: PayablesRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(VendorFormUiState())
    val ui: StateFlow<VendorFormUiState> = _ui.asStateFlow()

    fun loadForEdit(v: ApVendor) {
        _ui.value = VendorFormUiState(
            editingId = v.id,
            name = v.name,
            shortName = v.shortName.orEmpty(),
            contact = v.contact.orEmpty(),
            phone = v.phone.orEmpty(),
            fax = v.fax.orEmpty(),
            address1 = v.address1.orEmpty(),
            address2 = v.address2.orEmpty(),
            address3 = v.address3.orEmpty(),
            postalCode = v.postalCode.orEmpty(),
            account = v.account?.toLongFormat().orEmpty(),
            child = v.child?.toLongFormat().orEmpty(),
            vatAccount = v.vatAccount?.toLongFormat().orEmpty(),
            vatChild = v.vatChild?.toLongFormat().orEmpty(),
            apAccount = v.apAccount?.toLongFormat().orEmpty(),
            apChild = v.apChild?.toLongFormat().orEmpty(),
            vendorType = v.type.orEmpty(),
            status = v.status ?: "ACTIVE",
            vendorTerms = v.vendorTerms?.toLongFormat().orEmpty(),
            description = v.description.orEmpty(),
        )
    }

    fun resetForCreate() { _ui.value = VendorFormUiState() }

    fun update(transform: (VendorFormUiState) -> VendorFormUiState) { _ui.update(transform) }

    fun submit() {
        val st = _ui.value
        if (st.name.isBlank() || st.isSubmitting) return
        _ui.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            val today = LocalDate.now().toString()
            try {
                if (st.editingId == null) {
                    repo.createApVendor(
                        CreateApVendorRequest(
                            name = st.name,
                            shortName = st.shortName.ifBlank { null },
                            address1 = st.address1.ifBlank { null },
                            address2 = st.address2.ifBlank { null },
                            address3 = st.address3.ifBlank { null },
                            postalCode = st.postalCode.ifBlank { null },
                            phone = st.phone.ifBlank { null },
                            fax = st.fax.ifBlank { null },
                            account = st.account.toDoubleOrNull(),
                            child = st.child.toDoubleOrNull(),
                            vatAccount = st.vatAccount.toDoubleOrNull(),
                            vatChild = st.vatChild.toDoubleOrNull(),
                            apAccount = st.apAccount.toDoubleOrNull(),
                            apChild = st.apChild.toDoubleOrNull(),
                            description = st.description.ifBlank { null },
                            contact = st.contact.ifBlank { null },
                            type = st.vendorType.ifBlank { null },
                            status = st.status.ifBlank { "ACTIVE" },
                            vendorTerms = st.vendorTerms.toDoubleOrNull(),
                            createDate = today,
                            createUser = "MOBILE",
                        )
                    )
                } else {
                    repo.updateApVendor(
                        UpdateApVendorRequest(
                            id = st.editingId,
                            name = st.name,
                            shortName = st.shortName.ifBlank { null },
                            address1 = st.address1.ifBlank { null },
                            address2 = st.address2.ifBlank { null },
                            address3 = st.address3.ifBlank { null },
                            postalCode = st.postalCode.ifBlank { null },
                            phone = st.phone.ifBlank { null },
                            fax = st.fax.ifBlank { null },
                            account = st.account.toDoubleOrNull(),
                            child = st.child.toDoubleOrNull(),
                            vatAccount = st.vatAccount.toDoubleOrNull(),
                            vatChild = st.vatChild.toDoubleOrNull(),
                            apAccount = st.apAccount.toDoubleOrNull(),
                            apChild = st.apChild.toDoubleOrNull(),
                            description = st.description.ifBlank { null },
                            contact = st.contact.ifBlank { null },
                            type = st.vendorType.ifBlank { null },
                            status = st.status.ifBlank { null },
                            vendorTerms = st.vendorTerms.toDoubleOrNull(),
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

// ═══ Delete (scoped to a single vendor) ═════════════════════════════════════

@HiltViewModel
class VendorDeleteViewModel @Inject constructor(
    private val repo: PayablesRepository,
) : ViewModel() {
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    private val _deleted = MutableStateFlow(false)
    val deleted: StateFlow<Boolean> = _deleted.asStateFlow()

    fun delete(id: String) {
        _error.value = null
        viewModelScope.launch {
            try {
                repo.deleteApVendor(id)
                _deleted.value = true
            } catch (t: Throwable) {
                _error.value = t.localizedMessage
            }
        }
    }
}

internal fun Double.toLongFormat(): String = "%.0f".format(this)
