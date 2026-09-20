package com.nobleledger.mobile.ui.journals

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.data.model.JournalHeader
import com.nobleledger.mobile.ui.common.EmptyView
import com.nobleledger.mobile.ui.common.ErrorView
import com.nobleledger.mobile.ui.common.MoneyText
import com.nobleledger.mobile.ui.common.StatusPill
import com.nobleledger.mobile.ui.theme.NobleAmber
import com.nobleledger.mobile.ui.theme.NobleAmberSoft
import com.nobleledger.mobile.ui.theme.NobleAmberText
import com.nobleledger.mobile.ui.theme.NobleBlue
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.formatDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalsScreen(
    onBack: () -> Unit,
    vm: JournalsViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var selectedJournalId by remember { mutableStateOf<Int?>(null) }
    var creating by remember { mutableStateOf(false) }

    selectedJournalId?.let { journalId ->
        JournalDetailScreen(
            journalId = journalId,
            onBack = { selectedJournalId = null },
            onUpdate = vm::refresh,
        )
        return
    }

    if (creating) {
        CreateJournalScreen(
            onDismiss = { creating = false },
            onCreated = {
                creating = false
                vm.refresh()
            },
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Journals") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Create journal")
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            SingleChoiceSegmentedButtonRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                JournalFilterTab.entries.forEachIndexed { index, tab ->
                    SegmentedButton(
                        selected = ui.filter == tab,
                        onClick = { vm.setFilter(tab) },
                        shape = SegmentedButtonDefaults.itemShape(index, JournalFilterTab.entries.size),
                    ) {
                        Text(tab.label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = ui.isLoading,
                onRefresh = vm::refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    ui.error != null && ui.journals.isEmpty() ->
                        ErrorView(ui.error!!, onRetry = vm::refresh)

                    ui.filtered.isEmpty() && !ui.isLoading ->
                        EmptyView(Icons.Filled.Description, "No journals found.")

                    else -> LazyColumn(Modifier.fillMaxSize()) {
                        items(ui.filtered, key = { it.journalId }) { journal ->
                            JournalHeaderRow(
                                journal = journal,
                                modifier = Modifier.clickable { selectedJournalId = journal.journalId },
                            )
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
fun JournalHeaderRow(journal: JournalHeader, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(journal.description, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "J-${journal.journalId}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                journal.status?.let { JournalStatusPill(it, journal.booked) }
                if (journal.booked == true) {
                    StatusPill("Booked", color = NobleBlue, background = NobleBlue.copy(alpha = 0.15f))
                }
                journal.type?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                journal.evidenceCount?.let { count ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.AttachFile,
                            contentDescription = if (count > 0) {
                                "$count evidence attachments"
                            } else {
                                "No evidence attached"
                            },
                            tint = if (count > 0) NobleBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            "$count",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (count > 0) NobleBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            journal.transactionDate?.let {
                Text(
                    formatDate(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        journal.amount?.let { amount ->
            MoneyText(amount, color = if (amount < 0) NobleWarn else Color.Unspecified)
        }
    }
}

@Composable
private fun JournalStatusPill(status: String, booked: Boolean?) {
    when {
        booked == true -> StatusPill(status, color = NobleBlue, background = NobleBlue.copy(alpha = 0.15f))
        status.uppercase() == "OPEN" -> StatusPill(status, color = NobleAmberText, background = NobleAmberSoft)
        status.uppercase() == "CLOSED" -> StatusPill(
            status,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            background = MaterialTheme.colorScheme.surfaceVariant,
        )

        else -> StatusPill(status, color = NobleAmber, background = NobleAmberSoft)
    }
}
