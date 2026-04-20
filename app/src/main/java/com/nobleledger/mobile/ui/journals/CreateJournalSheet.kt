package com.nobleledger.mobile.ui.journals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import com.nobleledger.mobile.data.model.JournalTemplate
import com.nobleledger.mobile.util.currencyFormat
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateJournalSheet(
    onDismiss: () -> Unit,
    onCreated: () -> Unit,
    vm: CreateJournalViewModel = hiltViewModel(),
) {
    val state by vm.ui.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showTemplatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(state.created) { if (state.created) onCreated() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Create Journal") },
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
                // Template selector
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Template",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                    Surface(
                        onClick = { showTemplatePicker = true },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                state.selectedTemplate?.displayName ?: "Select a template (optional)",
                                color = if (state.selectedTemplate != null)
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

                FormField("Description", state.description, vm::setDescription)
                FormField("Amount", state.amount, vm::setAmount, keyboard = KeyboardType.Decimal)
                FormField("Type (e.g., JE, AP, AR)", state.journalType, vm::setType)
                FormField("Party ID (optional)", state.partyId, vm::setPartyId)
                FormField(
                    label = "Transaction Date",
                    value = state.transactionDate.toString(),
                    onChange = { input ->
                        runCatching { java.time.LocalDate.parse(input) }
                            .onSuccess { vm.setTransactionDate(it) }
                    },
                    placeholder = "yyyy-MM-dd",
                )

                // Lines
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Journal Lines", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    IconButton(onClick = { vm.addLine() }) {
                        Icon(Icons.Filled.Add, contentDescription = "Add line")
                    }
                }

                state.lines.forEach { line ->
                    EditableDetailLineView(
                        line = line,
                        onChange = { transform -> vm.updateLine(line.id, transform) },
                        onDelete = { vm.removeLine(line.id) },
                        canDelete = state.lines.size > 2,
                    )
                }

                // Balance
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Text(
                        "Debits: ${currencyFormat(state.totalDebit)}",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "Credits: ${currencyFormat(state.totalCredit)}",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                if (state.outOfBalance > 0.005) {
                    Text(
                        "Out of balance by ${currencyFormat(state.outOfBalance)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFC62828),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                Button(
                    onClick = { vm.submit() },
                    enabled = !state.isSubmitting && state.description.isNotBlank(),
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
                        Text("Create Journal")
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

    if (showTemplatePicker) {
        TemplatePickerDialog(
            templates = state.templates,
            selected = state.selectedTemplate,
            onSelect = {
                vm.selectTemplate(it)
                showTemplatePicker = false
            },
            onDismiss = { showTemplatePicker = false },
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    )
}

@Composable
private fun EditableDetailLineView(
    line: EditableDetailLine,
    onChange: ((EditableDetailLine) -> EditableDetailLine) -> Unit,
    onDelete: () -> Unit,
    canDelete: Boolean,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        shape = RoundedCornerShape(8.dp),
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = line.account,
                    onValueChange = { v -> onChange { it.copy(account = v) } },
                    label = { Text("Acct") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(96.dp),
                )
                OutlinedTextField(
                    value = line.child,
                    onValueChange = { v -> onChange { it.copy(child = v) } },
                    label = { Text("Child") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(84.dp),
                )
                OutlinedTextField(
                    value = line.description,
                    onValueChange = { v -> onChange { it.copy(description = v) } },
                    label = { Text("Desc") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = line.debit,
                    onValueChange = { v -> onChange { it.copy(debit = v) } },
                    label = { Text("Debit") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    placeholder = { Text("0.00") },
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = line.credit,
                    onValueChange = { v -> onChange { it.copy(credit = v) } },
                    label = { Text("Credit") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    placeholder = { Text("0.00") },
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = line.fund,
                    onValueChange = { v -> onChange { it.copy(fund = v) } },
                    label = { Text("Fund") },
                    singleLine = true,
                    modifier = Modifier.width(92.dp),
                )
                if (canDelete) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Remove line",
                            tint = Color(0xFFC62828),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplatePickerDialog(
    templates: List<JournalTemplate>,
    selected: JournalTemplate?,
    onSelect: (JournalTemplate?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Template") },
        text = {
            LazyColumn {
                item {
                    ListItem(
                        headlineContent = { Text("None") },
                        trailingContent = {
                            if (selected == null) Icon(Icons.Filled.Check, contentDescription = null)
                        },
                        modifier = Modifier.fillMaxWidth().padding(4.dp),
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onSelect(null) },
                        color = Color.Transparent,
                    ) { Box(Modifier.height(1.dp)) }
                    HorizontalDivider()
                }
                items(templates, key = { it.templateRef }) { t ->
                    Surface(
                        onClick = { onSelect(t) },
                        color = Color.Transparent,
                    ) {
                        ListItem(
                            headlineContent = { Text(t.displayName) },
                            supportingContent = t.description?.let { { Text(it) } },
                            trailingContent = {
                                if (selected?.templateRef == t.templateRef) {
                                    Icon(Icons.Filled.Check, contentDescription = null)
                                }
                            },
                        )
                    }
                    HorizontalDivider()
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
