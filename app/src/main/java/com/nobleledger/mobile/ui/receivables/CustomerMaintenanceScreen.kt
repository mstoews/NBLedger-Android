package com.nobleledger.mobile.ui.receivables

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.data.model.ArCustomer
import com.nobleledger.mobile.ui.common.ConfirmDialog
import com.nobleledger.mobile.ui.common.DetailRow
import com.nobleledger.mobile.ui.common.EmptyView
import com.nobleledger.mobile.ui.common.ErrorView
import com.nobleledger.mobile.ui.common.FormField
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.SectionLabel
import com.nobleledger.mobile.ui.common.StatusPill
import com.nobleledger.mobile.ui.common.SuccessPill
import com.nobleledger.mobile.ui.payables.asWholeNumber
import com.nobleledger.mobile.ui.theme.NobleWarn

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerMaintenanceScreen(
    onBack: () -> Unit,
    vm: CustomerMaintenanceViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<ArCustomer?>(null) }
    var editing by remember { mutableStateOf<ArCustomer?>(null) }
    var creating by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    if (creating || editing != null) {
        val customer = editing
        CustomerFormScreen(
            customer = customer,
            ui = ui,
            onDismiss = {
                vm.clearFormError()
                creating = false
                editing = null
            },
            onSubmit = { form ->
                val done = {
                    creating = false
                    editing = null
                    selected = null
                }
                if (customer == null) vm.create(form, done) else vm.update(customer, form, done)
            },
        )
        return
    }

    selected?.let { customer ->
        CustomerDetailScreen(
            customer = customer,
            ui = ui,
            onBack = { selected = null },
            onEdit = { editing = customer },
            onDelete = { vm.delete(customer) { selected = null } },
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AR Customers") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }) {
                Icon(Icons.Filled.Add, contentDescription = "New customer")
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            SingleChoiceSegmentedButtonRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                CustomerFilterTab.entries.forEachIndexed { index, tab ->
                    SegmentedButton(
                        selected = ui.filter == tab,
                        onClick = { vm.setFilter(tab) },
                        shape = SegmentedButtonDefaults.itemShape(index, CustomerFilterTab.entries.size),
                    ) {
                        Text(tab.label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            OutlinedTextField(
                value = ui.search,
                onValueChange = vm::setSearch,
                placeholder = { Text("Search customers") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )

            PullToRefreshBox(
                isRefreshing = ui.isLoading,
                onRefresh = vm::refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    ui.error != null && ui.customers.isEmpty() ->
                        ErrorView(ui.error!!, onRetry = vm::refresh)

                    ui.filtered.isEmpty() && !ui.isLoading ->
                        EmptyView(Icons.Filled.Groups, "No customers found.")

                    else -> LazyColumn(Modifier.fillMaxSize()) {
                        items(ui.filtered, key = { it.customerId }) { customer ->
                            CustomerRow(customer, Modifier.clickable { selected = customer })
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        item { Spacer(Modifier.height(80.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerRow(customer: ArCustomer, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(customer.customerName, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    customer.customerId,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                customer.customerStatus?.let { CustomerStatusBadge(it) }
                customer.customerType?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomerStatusBadge(status: String) {
    if (status.uppercase() == "ACTIVE") {
        SuccessPill(status)
    } else {
        StatusPill(
            status,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            background = MaterialTheme.colorScheme.surfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerDetailScreen(
    customer: ArCustomer,
    ui: CustomerMaintenanceUiState,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(customer.displayName) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit customer")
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
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionLabel("Contact", Modifier.padding(top = 8.dp, start = 4.dp))
            NobleCard(padding = 14.dp) {
                DetailRow("Customer ID", customer.customerId)
                DetailRow("Name", customer.customerName)
                customer.customerShortName?.let { DetailRow("Short Name", it) }
                customer.customerContact?.let { DetailRow("Contact", it) }
                customer.customerPhone?.let { DetailRow("Phone", it) }
                customer.customerFax?.let { DetailRow("Fax", it) }
            }

            SectionLabel("Address", Modifier.padding(top = 12.dp, start = 4.dp))
            NobleCard(padding = 14.dp) {
                customer.customerAddress1?.let { DetailRow("Address 1", it) }
                customer.customerAddress2?.let { DetailRow("Address 2", it) }
                customer.customerAddress3?.let { DetailRow("Address 3", it) }
                customer.customerPostalCode?.let { DetailRow("Postal Code", it) }
            }

            SectionLabel("Account links", Modifier.padding(top = 12.dp, start = 4.dp))
            NobleCard(padding = 14.dp) {
                DetailRow("Account", customer.customerAccount.asWholeNumber())
                DetailRow("Child", customer.customerChild.asWholeNumber())
                DetailRow("VAT Account", customer.customerVatAccount.asWholeNumber())
                DetailRow("VAT Child", customer.customerVatChild.asWholeNumber())
                DetailRow("AP Account", customer.customerApAccount.asWholeNumber())
                DetailRow("AP Child", customer.customerApChild.asWholeNumber())
            }

            SectionLabel("Info", Modifier.padding(top = 12.dp, start = 4.dp))
            NobleCard(padding = 14.dp) {
                customer.customerType?.let { DetailRow("Type", it) }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Status",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    customer.customerStatus?.let { CustomerStatusBadge(it) }
                }
                DetailRow("Terms (days)", customer.customerTerms.asWholeNumber())
                customer.customerDescription?.let { DetailRow("Description", it) }
            }

            ui.formError?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = NobleWarn,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            TextButton(
                onClick = { confirmDelete = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = NobleWarn)
                Text("  Delete Customer", color = NobleWarn)
            }

            Spacer(Modifier.height(32.dp))
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete this customer?",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerFormScreen(
    customer: ArCustomer?,
    ui: CustomerMaintenanceUiState,
    onDismiss: () -> Unit,
    onSubmit: (CustomerForm) -> Unit,
) {
    var form by remember(customer?.customerId) {
        mutableStateOf(customer?.let { CustomerForm.from(it) } ?: CustomerForm())
    }
    val isEditing = customer != null
    BackHandler(onBack = onDismiss)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isEditing) "Edit Customer" else "New Customer") },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { onSubmit(form) },
                        enabled = !ui.isSubmitting &&
                            form.name.isNotBlank() && form.customerId.isNotBlank(),
                    ) {
                        Text(if (isEditing) "Save" else "Create")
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
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionLabel("Contact", Modifier.padding(top = 8.dp, start = 4.dp))
            FormField(
                "Customer ID *",
                form.customerId,
                { form = form.copy(customerId = it) },
                // The id is the primary key: changing it on an existing row
                // would address a different customer, not rename this one.
                enabled = !isEditing,
            )
            FormField("Name *", form.name, { form = form.copy(name = it) })
            FormField("Short Name", form.shortName, { form = form.copy(shortName = it) })
            FormField("Contact", form.contact, { form = form.copy(contact = it) })
            FormField("Phone", form.phone, { form = form.copy(phone = it) }, keyboardType = KeyboardType.Phone)
            FormField("Fax", form.fax, { form = form.copy(fax = it) }, keyboardType = KeyboardType.Phone)

            SectionLabel("Address", Modifier.padding(top = 12.dp, start = 4.dp))
            FormField("Address 1", form.address1, { form = form.copy(address1 = it) })
            FormField("Address 2", form.address2, { form = form.copy(address2 = it) })
            FormField("Address 3", form.address3, { form = form.copy(address3 = it) })
            FormField("Postal Code", form.postalCode, { form = form.copy(postalCode = it) })

            SectionLabel("Account links", Modifier.padding(top = 12.dp, start = 4.dp))
            FormField("Account", form.account, { form = form.copy(account = it) }, keyboardType = KeyboardType.Number)
            FormField("Child", form.child, { form = form.copy(child = it) }, keyboardType = KeyboardType.Number)
            FormField("VAT Account", form.vatAccount, { form = form.copy(vatAccount = it) }, keyboardType = KeyboardType.Number)
            FormField("VAT Child", form.vatChild, { form = form.copy(vatChild = it) }, keyboardType = KeyboardType.Number)
            FormField("AP Account", form.apAccount, { form = form.copy(apAccount = it) }, keyboardType = KeyboardType.Number)
            FormField("AP Child", form.apChild, { form = form.copy(apChild = it) }, keyboardType = KeyboardType.Number)

            SectionLabel("Info", Modifier.padding(top = 12.dp, start = 4.dp))
            FormField("Type", form.type, { form = form.copy(type = it) })
            FormField("Status", form.status, { form = form.copy(status = it) })
            FormField("Terms (days)", form.terms, { form = form.copy(terms = it) }, keyboardType = KeyboardType.Number)
            FormField("Description", form.description, { form = form.copy(description = it) })

            ui.formError?.let { message ->
                Text(message, style = MaterialTheme.typography.bodyMedium, color = NobleWarn)
                if (ui.isConflict) {
                    TextButton(onClick = onDismiss) { Text("Discard & reload") }
                }
            }

            Spacer(Modifier.height(48.dp))
        }
    }
}
