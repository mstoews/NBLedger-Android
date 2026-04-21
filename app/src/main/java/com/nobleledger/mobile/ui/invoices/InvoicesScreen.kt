package com.nobleledger.mobile.ui.invoices

import android.app.Activity.RESULT_OK
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.nobleledger.mobile.data.model.InvoiceExtraction
import com.nobleledger.mobile.data.model.Payment
import com.nobleledger.mobile.data.model.Vendor
import com.nobleledger.mobile.ui.common.StatusChip
import com.nobleledger.mobile.util.currencyFormat
import com.nobleledger.mobile.util.loadInvoiceImage
import java.time.LocalDate

@Composable
fun InvoicesScreen(vm: CaptureInvoiceViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()

    Column(Modifier.fillMaxSize()) {
        InvoiceTabs(state.tab, onSelect = { vm.setTab(it) })
        when (state.tab) {
            InvoicesTab.Capture -> CaptureTab(vm)
            InvoicesTab.Confirm -> ConfirmTab(vm)
            InvoicesTab.Manual -> ManualTab()
            InvoicesTab.Payments -> PaymentsTab()
        }
    }
}

// ═══ Tab switcher ═══════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InvoiceTabs(selected: InvoicesTab, onSelect: (InvoicesTab) -> Unit) {
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        val tabs = InvoicesTab.entries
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

// ═══ Capture tab: scan / pick → preview → analyze ═══════════════════════════

@Composable
private fun CaptureTab(vm: CaptureInvoiceViewModel) {
    val state by vm.ui.collectAsState()
    val context = LocalContext.current
    val resolver = context.contentResolver

    // ML Kit Document Scanner launcher (returns an IntentSender we feed into
    // StartIntentSenderForResult — mirrors Swift's VNDocumentCameraViewController sheet).
    val scannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val scan = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            scan?.pages?.firstOrNull()?.imageUri?.let { uri ->
                loadInvoiceImage(resolver, uri)?.let { img ->
                    vm.setImage(img.bitmap, img.base64Jpeg)
                }
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        uri?.let {
            loadInvoiceImage(resolver, it)?.let { img ->
                vm.setImage(img.bitmap, img.base64Jpeg)
            }
        }
    }

    val launchScanner: () -> Unit = {
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(1)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        val client = GmsDocumentScanning.getClient(options)
        client.getStartScanIntent(context as androidx.activity.ComponentActivity)
            .addOnSuccessListener { sender ->
                scannerLauncher.launch(IntentSenderRequest.Builder(sender).build())
            }
            .addOnFailureListener {
                // Scanner unavailable (e.g. old Play Services) — fall back silently.
            }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CaptureSection(
            state = state,
            onScan = launchScanner,
            onPickPhoto = {
                photoPicker.launch(
                    androidx.activity.result.PickVisualMediaRequest(
                        ActivityResultContracts.PickVisualMedia.ImageOnly,
                    ),
                )
            },
            onClear = { vm.clearImage() },
        )

        if (state.bitmap != null && state.extraction == null && !state.isAnalyzing) {
            Button(
                onClick = { vm.analyze() },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(48.dp),
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Process with AI")
            }
        }

        if (state.isAnalyzing) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Analyzing invoice…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                )
            }
        }

        state.extraction?.let { ext ->
            ExtractionPreview(ext)
            Text(
                "Tap Confirm above to review and submit.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
        }

        MessagesSection(state.errorMessage, state.successMessage)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun CaptureSection(
    state: CaptureUiState,
    onScan: () -> Unit,
    onPickPhoto: () -> Unit,
    onClear: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        state.bitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Captured invoice",
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 240.dp)
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onClear,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text("Clear Image", color = Color(0xFFC62828))
            }
        } ?: Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                Icons.Filled.DocumentScanner,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                modifier = Modifier.size(48.dp),
            )
            Text(
                "Capture or select an invoice",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onScan) {
                    Icon(Icons.Filled.DocumentScanner, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Scan")
                }
                OutlinedButton(onClick = onPickPhoto) {
                    Icon(Icons.Filled.Photo, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Photos")
                }
            }
        }
    }
}

@Composable
private fun ExtractionPreview(ext: InvoiceExtraction) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Extracted Data", style = MaterialTheme.typography.titleSmall)
            ext.vendorName?.let { LineRow(Icons.Filled.Business, it) }
            ext.invoiceNumber?.let { LineRow(Icons.AutoMirrored.Filled.ReceiptLong, "Invoice #$it") }
            ext.amount?.let { LineRow(Icons.Filled.AttachMoney, currencyFormat(it)) }
            ext.date?.let { LineRow(Icons.Filled.CalendarMonth, it) }
        }
    }
}

@Composable
private fun LineRow(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun MessagesSection(error: String?, success: String?) {
    Column(
        Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        error?.let { Text(it, color = Color(0xFFC62828), style = MaterialTheme.typography.bodyMedium) }
        success?.let { Text(it, color = Color(0xFF2E7D32), style = MaterialTheme.typography.bodyMedium) }
    }
}

// ═══ Confirm tab ════════════════════════════════════════════════════════════

@Composable
private fun ConfirmTab(vm: CaptureInvoiceViewModel) {
    val state by vm.ui.collectAsState()
    var showVendorPicker by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        state.bitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 180.dp)
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
        }

        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Review Invoice", style = MaterialTheme.typography.titleSmall)
            ConfirmRow("Invoice #", state.invoiceNumber)
            ConfirmRow("Amount", if (state.amount.isBlank()) "—" else "$${state.amount}")
            ConfirmRow("Vendor", state.selectedVendor?.displayName ?: "Not selected")
            ConfirmRow("Description", state.description.ifBlank { "—" })
            ConfirmRow("Invoice Date", state.invoiceDate.toString())
            ConfirmRow("Due Date", state.dueDate.toString())
        }

        VendorSelector(
            selected = state.selectedVendor,
            onClick = { showVendorPicker = true },
        )

        Button(
            onClick = { vm.submit() },
            enabled = state.selectedVendor != null && state.amount.isNotBlank(),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(48.dp),
        ) {
            Text("Create Invoice")
        }

        MessagesSection(state.errorMessage, state.successMessage)
        Spacer(Modifier.height(24.dp))
    }

    if (showVendorPicker) {
        VendorPickerDialog(
            vendors = state.filteredVendors,
            search = state.vendorSearch,
            selected = state.selectedVendor,
            onSearch = vm::setVendorSearch,
            onSelect = { vm.selectVendor(it); showVendorPicker = false },
            onDismiss = { showVendorPicker = false },
        )
    }
}

@Composable
private fun ConfirmRow(label: String, value: String) {
    Row {
        Text(
            label,
            modifier = Modifier.width(110.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun VendorSelector(selected: Vendor?, onClick: () -> Unit) {
    Column(
        Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            "Vendor",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        )
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    selected?.displayName ?: "Select a vendor",
                    color = if (selected != null) MaterialTheme.colorScheme.onSurface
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

// ═══ Manual tab ═════════════════════════════════════════════════════════════

@Composable
private fun ManualTab(vm: ManualInvoiceViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    var showVendorPicker by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Invoice Details",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        FormField("Invoice Number", state.invoiceNumber, vm::setInvoiceNumber)
        FormField("Amount", state.amount, vm::setAmount, keyboard = KeyboardType.Decimal)
        FormField("Description", state.description, vm::setDescription)

        VendorSelector(
            selected = state.selectedVendor,
            onClick = { showVendorPicker = true },
        )

        FormField(
            "Invoice Date",
            state.invoiceDate.toString(),
            { s -> runCatching { LocalDate.parse(s) }.onSuccess(vm::setInvoiceDate) },
            placeholder = "yyyy-MM-dd",
        )
        FormField(
            "Due Date",
            state.dueDate.toString(),
            { s -> runCatching { LocalDate.parse(s) }.onSuccess(vm::setDueDate) },
            placeholder = "yyyy-MM-dd",
        )

        Button(
            onClick = { vm.submit() },
            enabled = !state.isSubmitting &&
                state.selectedVendor != null &&
                state.amount.isNotBlank(),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(48.dp),
        ) {
            if (state.isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Text("Submit Invoice")
            }
        }

        MessagesSection(state.error, state.success)
        Spacer(Modifier.height(24.dp))
    }

    if (showVendorPicker) {
        VendorPickerDialog(
            vendors = state.filteredVendors,
            search = state.vendorSearch,
            selected = state.selectedVendor,
            onSearch = vm::setVendorSearch,
            onSelect = { vm.selectVendor(it); showVendorPicker = false },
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

// ═══ Payments tab ═══════════════════════════════════════════════════════════

@Composable
private fun PaymentsTab(vm: InvoicePaymentsViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()

    when {
        state.isLoading && state.payments.isEmpty() -> Box(
            Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
        state.error != null && state.payments.isEmpty() -> Box(
            Modifier.fillMaxSize().padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(state.error!!, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { vm.refresh() }) { Text("Retry") }
            }
        }
        state.payments.isEmpty() -> Box(
            Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Filled.CreditCard,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier.size(48.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "No payments found.",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                )
            }
        }
        else -> LazyColumn(Modifier.fillMaxSize()) {
            items(state.payments, key = { it.transactionId }) { payment ->
                PaymentRow(payment)
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun PaymentRow(payment: Payment) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(payment.displayDescription, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 2.dp),
            ) {
                payment.vendorId?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                payment.status?.let {
                    StatusChip(it, paymentListStatusColor(it))
                    Spacer(Modifier.width(6.dp))
                }
                payment.transactionDate?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                }
            }
        }
        payment.amount?.let {
            Text(currencyFormat(it), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

private fun paymentListStatusColor(status: String): Color = when (status.uppercase()) {
    "OPEN" -> Color(0xFFEF6C00)
    "PAID" -> Color(0xFF2E7D32)
    "CLOSED" -> Color(0xFF616161)
    else -> Color(0xFF1976D2)
}
