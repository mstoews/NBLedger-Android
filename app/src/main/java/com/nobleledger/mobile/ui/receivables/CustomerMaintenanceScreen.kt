package com.nobleledger.mobile.ui.receivables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.nobleledger.mobile.data.model.ArCustomer
import com.nobleledger.mobile.ui.common.CenteredLoader
import com.nobleledger.mobile.ui.common.ConfirmDialog
import com.nobleledger.mobile.ui.common.DetailHeaderBar
import com.nobleledger.mobile.ui.common.EmptyView
import com.nobleledger.mobile.ui.common.ErrorView
import com.nobleledger.mobile.ui.common.LabeledRow
import com.nobleledger.mobile.ui.common.SectionCard
import com.nobleledger.mobile.ui.common.SectionHeader
import com.nobleledger.mobile.ui.common.StatusChip

@Composable
fun CustomerMaintenanceScreen(
    onBack: () -> Unit,
    vm: CustomerListViewModel = hiltViewModel(),
) {
    var selected by remember { mutableStateOf<ArCustomer?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<ArCustomer?>(null) }

    Column(Modifier.fillMaxSize()) {
        DetailHeaderBar(title = "AR Customers", onBack = onBack)
        when (val c = selected) {
            null -> CustomerListView(
                vm = vm,
                onSelect = { selected = it },
                onCreateClick = { showCreate = true },
            )
            else -> CustomerDetailView(
                customer = c,
                onBack = {
                    selected = null
                    vm.refresh()
                },
                onEdit = { editTarget = c },
            )
        }
    }

    if (showCreate) {
        CustomerFormSheet(
            existing = null,
            onDismiss = { showCreate = false },
            onSaved = {
                showCreate = false
                vm.refresh()
            },
        )
    }
    editTarget?.let { target ->
        CustomerFormSheet(
            existing = target,
            onDismiss = { editTarget = null },
            onSaved = {
                editTarget = null
                selected = null
                vm.refresh()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerListView(
    vm: CustomerListViewModel,
    onSelect: (ArCustomer) -> Unit,
    onCreateClick: () -> Unit,
) {
    val state by vm.ui.collectAsState()

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            FilterTabs(state.filter, onSelect = { vm.setFilter(it) })
            OutlinedTextField(
                value = state.search,
                onValueChange = { vm.setSearch(it) },
                label = { Text("Search customers") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )

            PullToRefreshBox(
                isRefreshing = state.isLoading,
                onRefresh = { vm.refresh() },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.isLoading && state.customers.isEmpty() ->
                        CenteredLoader("Loading customers…")
                    state.error != null && state.customers.isEmpty() ->
                        ErrorView(state.error!!) { vm.refresh() }
                    state.filtered.isEmpty() ->
                        EmptyView(Icons.Filled.Groups, "No customers found.")
                    else -> LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(state.filtered, key = { it.customerId }) { customer ->
                            CustomerRow(customer, onClick = { onSelect(customer) })
                            HorizontalDivider()
                        }
                        item { Spacer(Modifier.height(80.dp)) }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onCreateClick,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("New Customer") },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterTabs(selected: CustomerFilterTab, onSelect: (CustomerFilterTab) -> Unit) {
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        val tabs = CustomerFilterTab.entries
        tabs.forEachIndexed { idx, tab ->
            SegmentedButton(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
            ) {
                Text(tab.label)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerRow(customer: ArCustomer, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(customer.customerName, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    Text(
                        customer.customerId,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                    customer.customerStatus?.let {
                        Spacer(Modifier.width(6.dp))
                        val active = it.uppercase() == "ACTIVE"
                        StatusChip(it, if (active) Color(0xFF2E7D32) else Color(0xFF616161))
                    }
                    customer.customerType?.let {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        )
                    }
                }
            }
            if (!customer.customerPhone.isNullOrEmpty()) {
                Icon(
                    Icons.Filled.Phone,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                )
            }
        }
    }
}

// ═══ Detail ═════════════════════════════════════════════════════════════════

@Composable
private fun CustomerDetailView(
    customer: ArCustomer,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    deleteVm: CustomerDeleteViewModel = hiltViewModel(),
) {
    var showDelete by remember { mutableStateOf(false) }
    val error by deleteVm.error.collectAsState()
    val deleted by deleteVm.deleted.collectAsState()
    LaunchedEffect(deleted) { if (deleted) onBack() }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            customer.displayName,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        ContactSection(customer)
        AddressSection(customer)
        AccountLinksSection(customer)
        InfoSection(customer)
        error?.let {
            Text(
                it,
                color = Color(0xFFC62828),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        ActionsSection(onEdit = onEdit, onDelete = { showDelete = true })
        Spacer(Modifier.height(24.dp))
    }

    if (showDelete) {
        ConfirmDialog(
            title = "Delete this customer?",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = { showDelete = false; deleteVm.delete(customer.customerId) },
            onDismiss = { showDelete = false },
        )
    }
}

@Composable
private fun ContactSection(c: ArCustomer) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Contact")
        SectionCard {
            LabeledRow("Customer ID", c.customerId)
            LabeledRow("Name", c.customerName)
            c.customerShortName?.let { LabeledRow("Short Name", it) }
            c.customerContact?.let { LabeledRow("Contact", it) }
            c.customerPhone?.let { LabeledRow("Phone", it) }
            c.customerFax?.let { LabeledRow("Fax", it) }
        }
    }
}

@Composable
private fun AddressSection(c: ArCustomer) {
    if (listOf(c.customerAddress1, c.customerAddress2, c.customerAddress3, c.customerPostalCode)
            .all { it.isNullOrBlank() }) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Address")
        SectionCard {
            c.customerAddress1?.let { LabeledRow("Address 1", it) }
            c.customerAddress2?.let { LabeledRow("Address 2", it) }
            c.customerAddress3?.let { LabeledRow("Address 3", it) }
            c.customerPostalCode?.let { LabeledRow("Postal Code", it) }
        }
    }
}

@Composable
private fun AccountLinksSection(c: ArCustomer) {
    val hasAny = listOf(
        c.customerAccount, c.customerChild, c.customerVatAccount,
        c.customerVatChild, c.customerApAccount, c.customerApChild,
    ).any { it != null }
    if (!hasAny) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Account Links")
        SectionCard {
            c.customerAccount?.let { LabeledRow("Account", it.toLong0()) }
            c.customerChild?.let { LabeledRow("Child", it.toLong0()) }
            c.customerVatAccount?.let { LabeledRow("VAT Account", it.toLong0()) }
            c.customerVatChild?.let { LabeledRow("VAT Child", it.toLong0()) }
            c.customerApAccount?.let { LabeledRow("AR Account", it.toLong0()) }
            c.customerApChild?.let { LabeledRow("AR Child", it.toLong0()) }
        }
    }
}

@Composable
private fun InfoSection(c: ArCustomer) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Info")
        SectionCard {
            c.customerType?.let { LabeledRow("Type", it) }
            c.customerStatus?.let {
                val active = it.uppercase() == "ACTIVE"
                LabeledRow("Status") {
                    StatusChip(it, if (active) Color(0xFF2E7D32) else Color(0xFF616161))
                }
            }
            c.customerTerms?.let { LabeledRow("Terms (days)", it.toLong0()) }
            c.customerDescription?.let { LabeledRow("Description", it) }
        }
    }
}

@Composable
private fun ActionsSection(onEdit: () -> Unit, onDelete: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Actions")
        SectionCard {
            ActionRow("Edit Customer", Icons.Filled.Edit, onClick = onEdit)
            HorizontalDivider()
            ActionRow("Delete Customer", Icons.Filled.Delete, destructive = true, onClick = onDelete)
        }
    }
}

@Composable
private fun ActionRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val color = if (destructive) Color(0xFFC62828) else MaterialTheme.colorScheme.primary
    Surface(onClick = onClick, color = Color.Transparent) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, color = color, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

// ═══ Form sheet ═════════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerFormSheet(
    existing: ArCustomer?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    vm: CustomerFormViewModel = hiltViewModel(),
) {
    val state by vm.ui.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(existing?.customerId) {
        if (existing == null) vm.resetForCreate() else vm.loadForEdit(existing)
    }
    LaunchedEffect(state.saved) { if (state.saved) onSaved() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (state.isEditing) "Edit Customer" else "New Customer") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel")
                        }
                    },
                )
            },
        ) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FormSectionHeader("Contact")
                if (!state.isEditing) {
                    FormField("Customer ID *", state.customerId) { v ->
                        vm.update { it.copy(customerId = v) }
                    }
                }
                FormField("Name *", state.customerName) { v -> vm.update { it.copy(customerName = v) } }
                FormField("Short Name", state.shortName) { v -> vm.update { it.copy(shortName = v) } }
                FormField("Contact", state.contact) { v -> vm.update { it.copy(contact = v) } }
                FormField("Phone", state.phone, kb = KeyboardType.Phone) { v -> vm.update { it.copy(phone = v) } }
                FormField("Fax", state.fax, kb = KeyboardType.Phone) { v -> vm.update { it.copy(fax = v) } }

                FormSectionHeader("Address")
                FormField("Address 1", state.address1) { v -> vm.update { it.copy(address1 = v) } }
                FormField("Address 2", state.address2) { v -> vm.update { it.copy(address2 = v) } }
                FormField("Address 3", state.address3) { v -> vm.update { it.copy(address3 = v) } }
                FormField("Postal Code", state.postalCode) { v -> vm.update { it.copy(postalCode = v) } }

                FormSectionHeader("Account Links")
                FormField("Account", state.account, kb = KeyboardType.Number) { v -> vm.update { it.copy(account = v) } }
                FormField("Child", state.child, kb = KeyboardType.Number) { v -> vm.update { it.copy(child = v) } }
                FormField("VAT Account", state.vatAccount, kb = KeyboardType.Number) { v -> vm.update { it.copy(vatAccount = v) } }
                FormField("VAT Child", state.vatChild, kb = KeyboardType.Number) { v -> vm.update { it.copy(vatChild = v) } }
                FormField("AR Account", state.arAccount, kb = KeyboardType.Number) { v -> vm.update { it.copy(arAccount = v) } }
                FormField("AR Child", state.arChild, kb = KeyboardType.Number) { v -> vm.update { it.copy(arChild = v) } }

                FormSectionHeader("Info")
                FormField("Type", state.customerType) { v -> vm.update { it.copy(customerType = v) } }
                FormField("Status", state.status) { v -> vm.update { it.copy(status = v) } }
                FormField("Terms (days)", state.terms, kb = KeyboardType.Number) { v ->
                    vm.update { it.copy(terms = v) }
                }
                FormField("Description", state.description) { v -> vm.update { it.copy(description = v) } }

                Button(
                    onClick = { vm.submit() },
                    enabled = !state.isSubmitting &&
                        state.customerName.isNotBlank() &&
                        (state.isEditing || state.customerId.isNotBlank()),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(48.dp),
                ) {
                    if (state.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text(if (state.isEditing) "Save" else "Create")
                    }
                }

                state.error?.let {
                    Text(
                        it,
                        color = Color(0xFFC62828),
                        modifier = Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun FormSectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun FormField(
    label: String,
    value: String,
    kb: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = kb),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    )
}
