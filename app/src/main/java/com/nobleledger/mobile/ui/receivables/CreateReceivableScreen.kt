package com.nobleledger.mobile.ui.receivables

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nobleledger.mobile.ui.common.DateField
import com.nobleledger.mobile.ui.common.FormField
import com.nobleledger.mobile.ui.theme.NobleWarn

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateReceivableScreen(
    ui: ReceivablesUiState,
    onDismiss: () -> Unit,
    onSubmit: (ReceivableForm) -> Unit,
) {
    var form by remember { mutableStateOf(ReceivableForm()) }
    BackHandler(onBack = onDismiss)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Create Receivable") },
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
            Spacer(Modifier.height(8.dp))

            FormField("Customer ID", form.customerId, { form = form.copy(customerId = it) })
            FormField("Description", form.description, { form = form.copy(description = it) })
            FormField("Reference", form.reference, { form = form.copy(reference = it) })
            FormField("Receipt No", form.receiptNo, { form = form.copy(receiptNo = it) })
            FormField(
                "Amount",
                form.amount,
                { form = form.copy(amount = it) },
                keyboardType = KeyboardType.Decimal,
            )
            DateField("Transaction Date", form.transactionDate, { form = form.copy(transactionDate = it) })
            DateField("Due Date", form.dueDate, { form = form.copy(dueDate = it) })

            Button(
                onClick = { onSubmit(form) },
                enabled = !ui.isSubmitting && form.isValid,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (ui.isSubmitting) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Create Receivable")
                }
            }

            ui.formError?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = NobleWarn)
            }

            Spacer(Modifier.height(48.dp))
        }
    }
}
