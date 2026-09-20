package com.nobleledger.mobile.ui.signoff

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.data.model.AgingBill
import com.nobleledger.mobile.ui.common.CenteredLoader
import com.nobleledger.mobile.ui.common.EmptyView
import com.nobleledger.mobile.ui.common.ErrorView

/** The four approval states, as the queue's filter tabs. */
enum class SignOffFilterTab(val label: String, val status: String) {
    Pending("Pending", "PENDING"),
    Review("Review", "REVIEW"),
    Approved("Approved", "APPROVED"),
    Denied("Denied", "DENIED"),
}

/**
 * Administrator sign-off queue for AP bills. Bills move through the
 * server-side approval state machine: PENDING → REVIEW → APPROVED/DENIED.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentSignOffScreen(
    onBack: () -> Unit,
    vm: PaymentSignOffViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var selectedBill by remember { mutableStateOf<AgingBill?>(null) }

    selectedBill?.let { bill ->
        BillDetailScreen(
            bill = bill,
            vendorName = ui.vendorNames[bill.vendorId],
            readOnlyRole = ui.readOnlyRole,
            onBack = { selectedBill = null },
            onUpdated = vm::refresh,
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Payment Sign-Off") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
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
                SignOffFilterTab.entries.forEachIndexed { index, tab ->
                    SegmentedButton(
                        selected = ui.filter == tab,
                        onClick = { vm.setFilter(tab) },
                        shape = SegmentedButtonDefaults.itemShape(index, SignOffFilterTab.entries.size),
                    ) {
                        Text(tab.label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (ui.readOnlyRole) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.RemoveRedEye,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "  Your role is read-only for approvals",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            val filtered = ui.bills.filter { it.approvalStatus == ui.filter.status }

            when {
                ui.isLoading && ui.bills.isEmpty() -> CenteredLoader("Loading bills…")
                ui.error != null && ui.bills.isEmpty() ->
                    ErrorView(ui.error!!, onRetry = vm::refresh)

                filtered.isEmpty() -> EmptyView(
                    Icons.Filled.Verified,
                    "No ${ui.filter.label.lowercase()} bills",
                )

                else -> LazyColumn(Modifier.fillMaxSize()) {
                    items(filtered, key = { it.journalId }) { bill ->
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clickable { selectedBill = bill }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            SignOffBillRow(bill, ui.vendorNames[bill.vendorId])
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}
