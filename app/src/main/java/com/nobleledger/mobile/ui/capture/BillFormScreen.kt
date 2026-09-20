package com.nobleledger.mobile.ui.capture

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.ui.common.DateField
import com.nobleledger.mobile.ui.common.FormField
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.PickerField
import com.nobleledger.mobile.ui.common.SectionLabel
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.CapturePayload

/**
 * The bill form, shown both as the capture flow's Confirm step and as the
 * standalone Manual entry tab.
 */
@Composable
fun BillFormScreen(
    assetId: String?,
    capturedPayload: CapturePayload?,
    prefill: BillPrefill?,
    modifier: Modifier = Modifier,
    onDone: (() -> Unit)? = null,
    onViewInBooking: (() -> Unit)? = null,
    vm: BillFormViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var picker by remember { mutableStateOf<BillPicker?>(null) }

    LaunchedEffect(assetId) { vm.start(assetId, prefill) }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        capturedPayload?.previewBitmap()?.let { bitmap ->
            androidx.compose.foundation.Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Captured document",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 180.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
        }

        val savedJournalId = ui.savedJournalId
        if (savedJournalId != null) {
            SavedBillSection(
                journalId = savedJournalId,
                ui = ui,
                onRetryAttach = vm::attachDocumentIfNeeded,
                onViewInBooking = onViewInBooking,
                onNewBill = {
                    vm.startNewBill()
                    onDone?.invoke()
                },
            )
            return@Column
        }

        SectionLabel("Bill details", Modifier.padding(start = 4.dp))

        if (ui.isLoadingReferenceData) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(
                    "  Loading vendors and accounts…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        ui.referenceDataError?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = NobleWarn)
        }

        FormField("Invoice Number", ui.invoiceNumber, vm::onInvoiceNumber)
        FormField("Amount", ui.amount, vm::onAmount, keyboardType = KeyboardType.Decimal)
        FormField("Description", ui.description, vm::onDescription)

        PickerField(
            label = "Vendor",
            value = ui.selectedVendor?.displayName.orEmpty(),
            placeholder = "Select a vendor",
            onClick = { picker = BillPicker.Vendor },
        )
        PickerField(
            label = "Fund",
            value = ui.selectedFund?.displayName.orEmpty(),
            placeholder = "Select a fund",
            onClick = { picker = BillPicker.Fund },
        )
        PickerField(
            label = "Expense Account",
            value = ui.selectedAccount?.let { "${it.displayName} (${it.codeLabel})" }.orEmpty(),
            placeholder = "Select an account",
            onClick = { picker = BillPicker.Account },
        )

        DateField("Invoice Date", ui.invoiceDate, vm::onInvoiceDate)
        DateField("Due Date", ui.dueDate, vm::onDueDate)

        Button(
            onClick = vm::save,
            enabled = ui.canSubmit,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (ui.isSubmitting) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Text("Create Bill")
            }
        }

        ui.error?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = NobleWarn)
        }

        Spacer(Modifier.height(32.dp))
    }

    when (picker) {
        BillPicker.Vendor -> SearchPickerDialog(
            title = "Select Vendor",
            items = ui.vendors,
            label = { it.displayName },
            sublabel = { it.type },
            isSelected = { it.id == ui.selectedVendor?.id },
            onSelect = {
                vm.onVendor(it)
                picker = null
            },
            onDismiss = { picker = null },
        )

        BillPicker.Fund -> SearchPickerDialog(
            title = "Select Fund",
            items = ui.funds,
            label = { it.fund },
            sublabel = { it.description },
            isSelected = { it.id == ui.selectedFund?.id },
            onSelect = {
                vm.onFund(it)
                picker = null
            },
            onDismiss = { picker = null },
        )

        BillPicker.Account -> SearchPickerDialog(
            title = "Select Expense Account",
            items = ui.expenseAccounts,
            label = { it.displayName },
            sublabel = { it.codeLabel },
            isSelected = { it.id == ui.selectedAccount?.id },
            onSelect = {
                vm.onAccount(it)
                picker = null
            },
            onDismiss = { picker = null },
        )

        null -> Unit
    }
}

private enum class BillPicker { Vendor, Fund, Account }

@Composable
private fun SavedBillSection(
    journalId: Int,
    ui: BillFormUiState,
    onRetryAttach: () -> Unit,
    onViewInBooking: (() -> Unit)?,
    onNewBill: () -> Unit,
) {
    NobleCard(padding = 16.dp) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = NobleEmerald,
                modifier = Modifier.size(22.dp),
            )
            Text(
                "Bill created (journal #$journalId)",
                style = MaterialTheme.typography.titleSmall,
                color = NobleEmerald,
            )
        }
        if (ui.attachedAssetId != null) {
            Row(
                Modifier.padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Filled.AttachFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    "Document attached",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    ui.attachError?.let { message ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "The bill was saved, but attaching the document failed: $message",
                style = MaterialTheme.typography.bodyMedium,
                color = NobleWarn,
            )
            OutlinedButton(onClick = onRetryAttach) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("  Retry Attach")
            }
        }
    }

    BillDocumentsSection(journalId = journalId)

    if (onViewInBooking != null) {
        Button(
            onClick = onViewInBooking,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = NobleEmerald),
        ) {
            Text("View in Journal Booking", fontWeight = FontWeight.SemiBold)
        }
    }

    OutlinedButton(onClick = onNewBill, modifier = Modifier.fillMaxWidth()) {
        Text("New Invoice")
    }

    Spacer(Modifier.height(32.dp))
}

/** A searchable single-choice list, standing in for the iOS picker sheets. */
@Composable
private fun <T> SearchPickerDialog(
    title: String,
    items: List<T>,
    label: (T) -> String,
    sublabel: (T) -> String?,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(items, search) {
        if (search.isBlank()) items
        else items.filter {
            label(it).contains(search, ignoreCase = true) ||
                sublabel(it).orEmpty().contains(search, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    filtered.forEachIndexed { index, item ->
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        TextButton(
                            onClick = { onSelect(item) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(label(item), style = MaterialTheme.typography.bodyLarge)
                                sublabel(item)?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (isSelected(item)) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null)
                            }
                        }
                    }
                    if (filtered.isEmpty()) {
                        Text(
                            "Nothing matches that search.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
