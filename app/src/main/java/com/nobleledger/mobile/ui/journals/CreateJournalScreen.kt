package com.nobleledger.mobile.ui.journals

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.ui.common.DateField
import com.nobleledger.mobile.ui.common.FormField
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.PickerField
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.currencyFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateJournalScreen(
    onDismiss: () -> Unit,
    onCreated: () -> Unit,
    vm: CreateJournalViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var showTemplatePicker by remember { mutableStateOf(false) }
    BackHandler(onBack = onDismiss)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Create Journal") },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel")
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(4.dp))

            PickerField(
                label = "Template",
                value = ui.selectedTemplate?.displayName.orEmpty(),
                placeholder = "Select a template (optional)",
                onClick = { showTemplatePicker = true },
            )

            FormField("Description", ui.description, vm::onDescription)
            FormField("Amount", ui.amount, vm::onAmount, keyboardType = KeyboardType.Decimal)
            FormField("Type (e.g. JE, AP, AR)", ui.journalType, vm::onType)
            FormField("Party ID (optional)", ui.partyId, vm::onPartyId)
            DateField("Transaction Date", ui.transactionDate, vm::onTransactionDate)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Journal Lines",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = vm::addLine) {
                    Icon(Icons.Filled.AddCircleOutline, contentDescription = "Add line")
                }
            }

            ui.lines.forEach { line ->
                NobleCard(padding = 12.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FormField(
                            "Acct",
                            line.account,
                            { value -> vm.updateLine(line.id) { it.copy(account = value) } },
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.width(96.dp),
                        )
                        FormField(
                            "Child",
                            line.child,
                            { value -> vm.updateLine(line.id) { it.copy(child = value) } },
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.width(88.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    FormField(
                        "Description",
                        line.description,
                        { value -> vm.updateLine(line.id) { it.copy(description = value) } },
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FormField(
                            "Debit",
                            line.debit,
                            { value -> vm.updateLine(line.id) { it.copy(debit = value) } },
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f),
                        )
                        FormField(
                            "Credit",
                            line.credit,
                            { value -> vm.updateLine(line.id) { it.copy(credit = value) } },
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f),
                        )
                        FormField(
                            "Fund",
                            line.fund,
                            { value -> vm.updateLine(line.id) { it.copy(fund = value) } },
                            modifier = Modifier.width(88.dp),
                        )
                        IconButton(
                            onClick = { vm.removeLine(line.id) },
                            enabled = ui.lines.size > 2,
                        ) {
                            Icon(
                                Icons.Filled.RemoveCircleOutline,
                                contentDescription = "Remove line",
                                tint = NobleWarn,
                            )
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth()) {
                Text(
                    "Debits: ${currencyFormat(ui.totalDebit)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "Credits: ${currencyFormat(ui.totalCredit)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                )
            }

            if (!ui.isBalanced) {
                Text(
                    "Out of balance by ${currencyFormat(ui.outOfBalanceBy)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = NobleWarn,
                )
            }

            Button(
                onClick = { vm.submit(onCreated) },
                enabled = ui.canSubmit,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (ui.isSubmitting) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Create Journal")
                }
            }

            ui.error?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = NobleWarn)
            }

            Spacer(Modifier.height(48.dp))
        }
    }

    if (showTemplatePicker) {
        AlertDialog(
            onDismissRequest = { showTemplatePicker = false },
            title = { Text("Select Template") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                ) {
                    TextButton(
                        onClick = {
                            vm.applyTemplate(null)
                            showTemplatePicker = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("None", Modifier.weight(1f))
                    }
                    ui.templates.forEach { template ->
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        TextButton(
                            onClick = {
                                vm.applyTemplate(template)
                                showTemplatePicker = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(template.displayName, fontWeight = FontWeight.Medium)
                                template.description?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (template.templateRef == ui.selectedTemplate?.templateRef) {
                                Icon(Icons.Filled.Check, contentDescription = null)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showTemplatePicker = false }) { Text("Cancel") }
            },
        )
    }
}
