package com.nobleledger.mobile.ui.payables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import com.nobleledger.mobile.data.model.Vendor
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePayableSheet(
    onDismiss: () -> Unit,
    onCreated: () -> Unit,
    vm: CreatePayableViewModel = hiltViewModel(),
) {
    val state by vm.ui.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showVendorPicker by remember { mutableStateOf(false) }

    LaunchedEffect(state.created) { if (state.created) onCreated() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Create Payable") },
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "New Payable",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )

                // Vendor selector
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Vendor",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                    Surface(
                        onClick = { showVendorPicker = true },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                state.selectedVendor?.displayName ?: "Select a vendor",
                                color = if (state.selectedVendor != null)
                                    MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            )
                        }
                    }
                }

                FormField("Invoice #", state.invoiceId, vm::setInvoiceId)
                FormField("Description", state.description, vm::setDescription)
                FormField("Reference", state.reference, vm::setReference)
                FormField("Order #", state.orderNo, vm::setOrderNo)
                FormField("Amount", state.amount, vm::setAmount, keyboard = KeyboardType.Decimal)
                FormField(
                    "Transaction Date",
                    state.transactionDate.toString(),
                    onChange = { s -> runCatching { LocalDate.parse(s) }.onSuccess(vm::setTransactionDate) },
                    placeholder = "yyyy-MM-dd",
                )
                FormField(
                    "Due Date",
                    state.dueDate.toString(),
                    onChange = { s -> runCatching { LocalDate.parse(s) }.onSuccess(vm::setDueDate) },
                    placeholder = "yyyy-MM-dd",
                )

                Button(
                    onClick = { vm.submit() },
                    enabled = !state.isSubmitting &&
                        state.selectedVendor != null &&
                        state.amount.isNotBlank(),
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
                        Text("Create Payable")
                    }
                }

                state.error?.let {
                    Text(
                        it,
                        color = Color(0xFFC62828),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }

    if (showVendorPicker) {
        VendorPickerDialog(
            vendors = state.filteredVendors,
            search = state.vendorSearch,
            selected = state.selectedVendor,
            onSearch = vm::setVendorSearch,
            onSelect = {
                vm.selectVendor(it)
                showVendorPicker = false
            },
            onDismiss = { showVendorPicker = false },
        )
    }
}

@Composable
private fun FormField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    keyboard: KeyboardType = KeyboardType.Text,
    placeholder: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    )
}

@Composable
private fun VendorPickerDialog(
    vendors: List<Vendor>,
    search: String,
    selected: Vendor?,
    onSearch: (String) -> Unit,
    onSelect: (Vendor) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Vendor") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = onSearch,
                    label = { Text("Search vendors") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(vendors, key = { it.partyId }) { v ->
                        Surface(onClick = { onSelect(v) }, color = Color.Transparent) {
                            ListItem(
                                headlineContent = { Text(v.displayName) },
                                supportingContent = v.partyType?.let { { Text(it) } },
                                trailingContent = {
                                    if (selected?.partyId == v.partyId) {
                                        Icon(Icons.Filled.Check, contentDescription = null)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

