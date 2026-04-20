package com.nobleledger.mobile.ui.journals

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.nobleledger.mobile.data.model.JournalHeader
import com.nobleledger.mobile.util.currencyFormat

@Composable
fun JournalsScreen(vm: JournalsListViewModel = hiltViewModel()) {
    var selectedJournalId by rememberSaveable { mutableStateOf<Int?>(null) }
    var showCreate by rememberSaveable { mutableStateOf(false) }

    when {
        selectedJournalId != null -> JournalDetailScreen(
            journalId = selectedJournalId!!,
            onBack = {
                selectedJournalId = null
                vm.refresh()
            },
        )
        else -> JournalsListView(
            vm = vm,
            onSelectJournal = { selectedJournalId = it },
            onCreateClick = { showCreate = true },
        )
    }

    if (showCreate) {
        CreateJournalSheet(
            onDismiss = { showCreate = false },
            onCreated = {
                showCreate = false
                vm.refresh()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JournalsListView(
    vm: JournalsListViewModel,
    onSelectJournal: (Int) -> Unit,
    onCreateClick: () -> Unit,
) {
    val state by vm.ui.collectAsState()

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            FilterTabs(state.filter, onSelect = { vm.setFilter(it) })

            PullToRefreshBox(
                isRefreshing = state.isLoading,
                onRefresh = { vm.refresh() },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.isLoading && state.journals.isEmpty() -> CenteredLoader("Loading journals…")
                    state.error != null && state.journals.isEmpty() ->
                        ErrorView(state.error!!) { vm.refresh() }
                    state.filtered.isEmpty() -> EmptyView()
                    else -> LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(state.filtered, key = { it.journalId }) { journal ->
                            JournalHeaderRow(journal, onClick = { onSelectJournal(journal.journalId) })
                            HorizontalDivider()
                        }
                        item { Spacer(Modifier.height(80.dp)) }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onCreateClick,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("New Journal") },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterTabs(selected: JournalFilterTab, onSelect: (JournalFilterTab) -> Unit) {
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        val tabs = JournalFilterTab.entries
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
private fun JournalHeaderRow(journal: JournalHeader, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(journal.description, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    Text(
                        "J-${journal.journalId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                    journal.status?.let {
                        Spacer(Modifier.width(6.dp))
                        StatusChip(it, journalStatusColor(it, journal.booked))
                    }
                    if (journal.booked == true) {
                        Spacer(Modifier.width(6.dp))
                        StatusChip("Booked", Color(0xFF1976D2))
                    }
                    journal.type?.let {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        )
                    }
                }
                journal.transactionDate?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                }
            }
            journal.amount?.let { amt ->
                Text(
                    currencyFormat(amt),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = if (amt < 0) Color(0xFFC62828) else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
internal fun StatusChip(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.15f),
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

internal fun journalStatusColor(status: String, booked: Boolean?): Color {
    if (booked == true) return Color(0xFF1976D2)
    return when (status.uppercase()) {
        "OPEN" -> Color(0xFFEF6C00)
        "CLOSED" -> Color(0xFF616161)
        else -> Color(0xFF1976D2)
    }
}

@Composable
private fun CenteredLoader(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(12.dp))
            Text(text, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun ErrorView(message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.size(40.dp),
            )
            Text(
                message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
            )
            Button(onClick = onRetry) { Text("Retry") }
        }
    }
}

@Composable
private fun EmptyView() {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.AutoMirrored.Filled.List,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                modifier = Modifier.size(48.dp),
            )
            Text(
                "No journals found.",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            )
        }
    }
}
