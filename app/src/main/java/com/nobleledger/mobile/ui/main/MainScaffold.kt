package com.nobleledger.mobile.ui.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.nobleledger.mobile.ui.accounts.AccountsScreen
import com.nobleledger.mobile.ui.banking.BankingScreen
import com.nobleledger.mobile.ui.chat.AgentChatScreen
import com.nobleledger.mobile.ui.dashboard.DashboardScreen
import com.nobleledger.mobile.ui.invoices.InvoicesScreen
import com.nobleledger.mobile.ui.journals.JournalsScreen
import com.nobleledger.mobile.ui.payables.PayablesScreen
import com.nobleledger.mobile.ui.receivables.ReceivablesScreen
import com.nobleledger.mobile.ui.settings.SettingsScreen
import kotlinx.coroutines.launch

private enum class Tab(val label: String, val icon: ImageVector) {
    Dashboard("Dashboard", Icons.Filled.Dashboard),
    Accounts("Accounts", Icons.Filled.AccountBalance),
    Journals("Journals", Icons.Filled.RequestQuote),
    Invoices("Invoices", Icons.AutoMirrored.Filled.ReceiptLong),
    More("More", Icons.Filled.MoreHoriz),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScaffold(onLogout: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf(Tab.Dashboard) }
    var moreDest by rememberSaveable { mutableStateOf<MoreDestination?>(null) }
    var showChat by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    val inMoreDetail = selected == Tab.More && moreDest != null
    val title = when {
        inMoreDetail -> moreDest!!.label
        else -> selected.label
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (inMoreDetail) {
                        IconButton(onClick = { moreDest = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selected == tab,
                        onClick = {
                            if (selected == tab && tab == Tab.More) {
                                moreDest = null
                            } else {
                                selected = tab
                                if (tab != Tab.More) moreDest = null
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        alwaysShowLabel = false,
                    )
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showChat = true }) {
                Icon(Icons.Filled.Chat, contentDescription = "AI Assistant")
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (selected) {
                Tab.Dashboard -> DashboardScreen()
                Tab.Accounts -> AccountsScreen()
                Tab.Journals -> JournalsScreen()
                Tab.Invoices -> InvoicesScreen()
                Tab.More -> when (moreDest) {
                    null -> MoreScreen(onSelect = { moreDest = it })
                    MoreDestination.Payables -> PayablesScreen()
                    MoreDestination.Banking -> BankingScreen()
                    MoreDestination.Receivables -> ReceivablesScreen()
                    MoreDestination.Settings -> SettingsScreen(onLogout = onLogout)
                }
            }
        }
    }

    if (showChat) {
        ModalBottomSheet(
            onDismissRequest = { showChat = false },
            sheetState = sheetState,
        ) {
            AgentChatScreen(onDismiss = {
                scope.launch { sheetState.hide() }
                showChat = false
            })
        }
    }
}
