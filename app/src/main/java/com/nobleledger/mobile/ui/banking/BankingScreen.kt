package com.nobleledger.mobile.ui.banking

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.nobleledger.mobile.data.model.BankAccount
import com.nobleledger.mobile.data.model.BankTransaction
import com.nobleledger.mobile.util.currencyFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankingScreen(vm: BankingViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    val isRefreshing = state.isLoadingAccounts || state.isLoadingTransactions

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { vm.refresh() },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            // ── Accounts section ───────────────────────────────────────────
            item { SectionHeader("Accounts") }

            if (state.isLoadingAccounts && state.accounts.isEmpty()) {
                item { LoadingRow("Loading accounts…") }
            } else if (state.accounts.isEmpty()) {
                item { EmptyAccountsCard() }
            } else {
                items(state.accounts, key = { it.id }) { account ->
                    BankAccountRow(
                        account = account,
                        isSelected = state.selectedAccountId == account.id,
                        onClick = { vm.selectAccount(account) },
                    )
                    HorizontalDivider()
                }
            }

            // ── Transactions section ───────────────────────────────────────
            item {
                Spacer(Modifier.height(16.dp))
                val title = state.accounts
                    .firstOrNull { it.id == state.selectedAccountId }
                    ?.displayName
                    ?.let { "Transactions — $it" }
                    ?: "Transactions"
                SectionHeader(title)
            }

            when {
                state.isLoadingTransactions && state.filteredTransactions.isEmpty() ->
                    item { LoadingRow("Loading transactions…") }
                state.filteredTransactions.isEmpty() && state.selectedAccountId != null ->
                    item { InfoRow("No transactions found.") }
                state.filteredTransactions.isEmpty() && state.accounts.isNotEmpty() ->
                    item { InfoRow("Select an account to view transactions.") }
                else -> items(
                    state.filteredTransactions,
                    key = { it.id },
                ) { txn ->
                    BankTransactionRow(txn)
                    HorizontalDivider()
                }
            }

            state.error?.let { err ->
                item {
                    Text(
                        err,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }

            // ── Plaid connect stub ─────────────────────────────────────────
            item {
                Spacer(Modifier.height(24.dp))
                PlaidConnectStub(
                    isCreating = state.isCreatingLinkToken,
                    linkToken = state.linkToken,
                    onConnect = { vm.beginPlaidLink() },
                    onDismissLinkToken = { vm.consumeLinkToken() },
                )
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun LoadingRow(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun InfoRow(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
    )
}

@Composable
private fun EmptyAccountsCard() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            Icons.Filled.AccountBalance,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            modifier = Modifier.size(40.dp),
        )
        Text(
            "No bank accounts linked.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
        Text(
            "Tap Connect Bank below to link a bank via Plaid.",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
        )
    }
}

@Composable
private fun BankAccountRow(
    account: BankAccount,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(
                if (isSelected)
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                else
                    Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                account.displayName,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                account.institutionName?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                (account.subtype ?: account.type)?.let {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    ) {
                        Text(
                            it.replaceFirstChar { ch -> ch.uppercase() },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 11.sp,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                }
                account.mask?.let {
                    Text(
                        "••$it",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            account.currentBalance?.let {
                Text(
                    currencyFormat(it, account.isoCurrencyCode),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            account.availableBalance?.let {
                Text(
                    "Avail: ${currencyFormat(it, account.isoCurrencyCode)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                )
            }
        }
    }
}

@Composable
private fun BankTransactionRow(txn: BankTransaction) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                txn.displayName,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                txn.date?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                txn.primaryCategory?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                if (txn.pending == true) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFFFE0B2),
                    ) {
                        Text(
                            "Pending",
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            color = Color(0xFFB26A00),
                            fontSize = 10.sp,
                        )
                    }
                }
            }
        }
        txn.amount?.let {
            Text(
                currencyFormat(it, txn.isoCurrencyCode),
                style = MaterialTheme.typography.bodyLarge,
                color = if (it < 0) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun PlaidConnectStub(
    isCreating: Boolean,
    linkToken: String?,
    onConnect: () -> Unit,
    onDismissLinkToken: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Button(
            onClick = onConnect,
            enabled = !isCreating,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            if (isCreating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Text("Connect Bank Account")
            }
        }
        linkToken?.let { token ->
            Spacer(Modifier.height(12.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        "Plaid Link token received (stub)",
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        "Wire up the Plaid SDK launcher and call " +
                            "PlaidHandler.create(LinkTokenConfiguration(token = …)).open(...).",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Text(
                        "Token: ${token.take(24)}…",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(top = 4.dp),
                        fontSize = 10.sp,
                    )
                    Button(
                        onClick = onDismissLinkToken,
                        modifier = Modifier.padding(top = 8.dp),
                    ) { Text("Dismiss") }
                }
            }
        }
    }
}
