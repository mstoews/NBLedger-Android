package com.nobleledger.mobile.ui.payables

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
import androidx.compose.material.icons.filled.People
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
import com.nobleledger.mobile.data.model.ApVendor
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
fun VendorMaintenanceScreen(
    onBack: () -> Unit,
    vm: VendorListViewModel = hiltViewModel(),
) {
    var selected by remember { mutableStateOf<ApVendor?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<ApVendor?>(null) }

    Column(Modifier.fillMaxSize()) {
        DetailHeaderBar(title = "AP Vendors", onBack = onBack)
        when (val v = selected) {
            null -> VendorListView(
                vm = vm,
                onSelect = { selected = it },
                onCreateClick = { showCreate = true },
            )
            else -> VendorDetailView(
                vendor = v,
                onBack = {
                    selected = null
                    vm.refresh()
                },
                onEdit = { editTarget = v },
            )
        }
    }

    if (showCreate) {
        VendorFormSheet(
            existing = null,
            onDismiss = { showCreate = false },
            onSaved = {
                showCreate = false
                vm.refresh()
            },
        )
    }
    editTarget?.let { target ->
        VendorFormSheet(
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
private fun VendorListView(
    vm: VendorListViewModel,
    onSelect: (ApVendor) -> Unit,
    onCreateClick: () -> Unit,
) {
    val state by vm.ui.collectAsState()

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            FilterTabs(state.filter, onSelect = { vm.setFilter(it) })
            OutlinedTextField(
                value = state.search,
                onValueChange = { vm.setSearch(it) },
                label = { Text("Search vendors") },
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
                    state.isLoading && state.vendors.isEmpty() ->
                        CenteredLoader("Loading vendors…")
                    state.error != null && state.vendors.isEmpty() ->
                        ErrorView(state.error!!) { vm.refresh() }
                    state.filtered.isEmpty() ->
                        EmptyView(Icons.Filled.People, "No vendors found.")
                    else -> LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(state.filtered, key = { it.id }) { vendor ->
                            VendorRow(vendor, onClick = { onSelect(vendor) })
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
            text = { Text("New Vendor") },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterTabs(selected: VendorFilterTab, onSelect: (VendorFilterTab) -> Unit) {
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        val tabs = VendorFilterTab.entries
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
private fun VendorRow(vendor: ApVendor, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(vendor.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    vendor.shortName?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    vendor.status?.let {
                        val active = it.uppercase() == "ACTIVE"
                        StatusChip(it, if (active) Color(0xFF2E7D32) else Color(0xFF616161))
                        Spacer(Modifier.width(6.dp))
                    }
                    vendor.type?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        )
                    }
                }
            }
            if (!vendor.phone.isNullOrEmpty()) {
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
private fun VendorDetailView(
    vendor: ApVendor,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    deleteVm: VendorDeleteViewModel = hiltViewModel(),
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
            vendor.displayName,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        ContactSection(vendor)
        AddressSection(vendor)
        AccountLinksSection(vendor)
        InfoSection(vendor)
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
            title = "Delete this vendor?",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = { showDelete = false; deleteVm.delete(vendor.id) },
            onDismiss = { showDelete = false },
        )
    }
}

@Composable
private fun ContactSection(v: ApVendor) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Contact")
        SectionCard {
            LabeledRow("Name", v.name)
            v.shortName?.let { LabeledRow("Short Name", it) }
            v.contact?.let { LabeledRow("Contact", it) }
            v.phone?.let { LabeledRow("Phone", it) }
            v.fax?.let { LabeledRow("Fax", it) }
        }
    }
}

@Composable
private fun AddressSection(v: ApVendor) {
    if (listOf(v.address1, v.address2, v.address3, v.postalCode).all { it.isNullOrBlank() }) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Address")
        SectionCard {
            v.address1?.let { LabeledRow("Address 1", it) }
            v.address2?.let { LabeledRow("Address 2", it) }
            v.address3?.let { LabeledRow("Address 3", it) }
            v.postalCode?.let { LabeledRow("Postal Code", it) }
        }
    }
}

@Composable
private fun AccountLinksSection(v: ApVendor) {
    val hasAny = listOf(v.account, v.child, v.vatAccount, v.vatChild, v.apAccount, v.apChild).any { it != null }
    if (!hasAny) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Account Links")
        SectionCard {
            v.account?.let { LabeledRow("Account", it.toLongFormat()) }
            v.child?.let { LabeledRow("Child", it.toLongFormat()) }
            v.vatAccount?.let { LabeledRow("VAT Account", it.toLongFormat()) }
            v.vatChild?.let { LabeledRow("VAT Child", it.toLongFormat()) }
            v.apAccount?.let { LabeledRow("AP Account", it.toLongFormat()) }
            v.apChild?.let { LabeledRow("AP Child", it.toLongFormat()) }
        }
    }
}

@Composable
private fun InfoSection(v: ApVendor) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Info")
        SectionCard {
            v.type?.let { LabeledRow("Type", it) }
            v.status?.let {
                val active = it.uppercase() == "ACTIVE"
                LabeledRow("Status") {
                    StatusChip(it, if (active) Color(0xFF2E7D32) else Color(0xFF616161))
                }
            }
            v.vendorTerms?.let { LabeledRow("Terms (days)", it.toLongFormat()) }
            v.description?.let { LabeledRow("Description", it) }
        }
    }
}

@Composable
private fun ActionsSection(onEdit: () -> Unit, onDelete: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Actions")
        SectionCard {
            ActionRow("Edit Vendor", Icons.Filled.Edit, onClick = onEdit)
            HorizontalDivider()
            ActionRow("Delete Vendor", Icons.Filled.Delete, destructive = true, onClick = onDelete)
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
private fun VendorFormSheet(
    existing: ApVendor?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    vm: VendorFormViewModel = hiltViewModel(),
) {
    val state by vm.ui.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(existing?.id) {
        if (existing == null) vm.resetForCreate() else vm.loadForEdit(existing)
    }
    LaunchedEffect(state.saved) { if (state.saved) onSaved() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (state.isEditing) "Edit Vendor" else "New Vendor") },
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
                FormField("Name *", state.name) { v -> vm.update { it.copy(name = v) } }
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
                FormField("AP Account", state.apAccount, kb = KeyboardType.Number) { v -> vm.update { it.copy(apAccount = v) } }
                FormField("AP Child", state.apChild, kb = KeyboardType.Number) { v -> vm.update { it.copy(apChild = v) } }

                FormSectionHeader("Info")
                FormField("Type", state.vendorType) { v -> vm.update { it.copy(vendorType = v) } }
                FormField("Status", state.status) { v -> vm.update { it.copy(status = v) } }
                FormField("Terms (days)", state.vendorTerms, kb = KeyboardType.Number) { v ->
                    vm.update { it.copy(vendorTerms = v) }
                }
                FormField("Description", state.description) { v -> vm.update { it.copy(description = v) } }

                Button(
                    onClick = { vm.submit() },
                    enabled = !state.isSubmitting && state.name.isNotBlank(),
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
