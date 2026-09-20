package com.nobleledger.mobile.ui.banking

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.data.model.BankAccount
import com.nobleledger.mobile.data.model.CashMovement
import com.nobleledger.mobile.ui.common.OpenPill
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleEmeraldSoft
import com.nobleledger.mobile.ui.theme.NobleHeroGradient
import com.nobleledger.mobile.ui.theme.NobleRadius
import com.nobleledger.mobile.ui.theme.NobleSlate
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.currencyFormat
import com.nobleledger.mobile.util.formatDate
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankingScreen(
    onBack: () -> Unit,
    vm: BankingViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()

    val plaidLauncher = rememberPlaidLinkLauncher(
        onSuccess = vm::exchangePublicToken,
        onExit = vm::onLinkExit,
    )
    LaunchPlaidLinkWhenReady(ui.linkToken, plaidLauncher, vm::onLinkLaunched)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Banking") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = vm::syncNow,
                        enabled = !ui.isSyncing && ui.accounts.isNotEmpty(),
                    ) {
                        Icon(Icons.Filled.Sync, contentDescription = "Sync now")
                    }
                    TextButton(onClick = vm::connectBank, enabled = !ui.isLinkingBank) {
                        if (ui.isLinkingBank) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Connect", fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = ui.isLoadingAccounts,
            onRefresh = vm::loadAccounts,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
        ) {
            Column(Modifier.fillMaxSize()) {
                AccountCards(ui, vm::selectAccount)

                // With nothing linked, the accounts empty state above already
                // says everything; a bare "Cash movements" header under it
                // just looks like a section that failed to load.
                if (ui.accounts.isNotEmpty()) {
                    MovementsList(ui, vm::setOutstandingOnly)
                }
            }
        }
    }
}

@Composable
private fun AccountCards(ui: BankingUiState, onSelect: (BankAccount) -> Unit) {
    when {
        ui.isLoadingAccounts && ui.accounts.isEmpty() -> Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 40.dp),
            contentAlignment = Alignment.Center,
        ) { CircularProgressIndicator() }

        ui.accounts.isEmpty() -> Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Filled.AccountBalance,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp),
            )
            Text(
                "No bank accounts linked.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Tap Connect to link one via Plaid.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        else -> Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ui.accounts.forEach { account ->
                BankAccountCard(
                    account = account,
                    isSelected = ui.selectedAccountId == account.id,
                    modifier = Modifier.clickable { onSelect(account) },
                )
            }
        }
    }
}

@Composable
private fun BankAccountCard(
    account: BankAccount,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(NobleRadius.card)
    val onCard = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
    val onCardMuted = if (isSelected) {
        Color.White.copy(alpha = 0.8f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier
            .width(210.dp)
            .height(150.dp)
            .shadow(if (isSelected) 8.dp else 1.dp, shape, clip = false)
            .then(
                if (isSelected) {
                    Modifier.background(NobleHeroGradient, shape)
                } else {
                    Modifier.background(MaterialTheme.colorScheme.surface, shape)
                }
            )
            .padding(16.dp)
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    account.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = onCard,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                account.subtype?.let {
                    Text(
                        it.replaceFirstChar(Char::uppercase),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = onCardMuted,
                    )
                }
            }
            account.institutionName?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = onCardMuted, maxLines = 1)
            }
            account.mask?.let {
                Text("···· $it", style = MaterialTheme.typography.bodySmall, color = onCardMuted)
            }
            account.balanceCurrent?.let { current ->
                Text(
                    currencyFormat(current, account.currency),
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = onCard,
                    modifier = Modifier.padding(top = 8.dp),
                )
                account.balanceAvailable?.takeIf { it != current }?.let { available ->
                    Text(
                        "${currencyFormat(available, account.currency)} available",
                        style = MaterialTheme.typography.bodySmall,
                        color = onCardMuted,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Unmapped is a normal state for a freshly linked account, and
                // worth surfacing: an unmapped account cannot be used as a
                // payment source.
                if (account.glChild != null) {
                    Text(
                        "GL ${account.glChild}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = onCard,
                    )
                } else {
                    Text(
                        "No GL mapping",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isSelected) onCardMuted else NobleWarn,
                    )
                }
                account.fund?.let {
                    Text("· $it", style = MaterialTheme.typography.bodySmall, color = onCardMuted, maxLines = 1)
                }
                Spacer(Modifier.weight(1f))
                if (!account.active) OpenPill("Paused")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MovementsList(ui: BankingUiState, onOutstandingOnly: (Boolean) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Cash movements",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                if (ui.selectedAccountId != null) {
                    FilterChip(
                        selected = ui.outstandingOnly,
                        onClick = { onOutstandingOnly(!ui.outstandingOnly) },
                        label = { Text("Outstanding only") },
                    )
                }
            }
        }

        when {
            ui.isLoadingMovements -> item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            }

            ui.movements.isEmpty() -> item {
                Text(
                    when {
                        ui.selectedAccountId != null && ui.outstandingOnly ->
                            "Nothing outstanding in this window."
                        ui.selectedAccountId != null -> "No cash movements in this window."
                        else -> "Select an account to view its cash movements."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                )
            }

            else -> items(ui.movements, key = { it.id }) { movement ->
                CashMovementRow(movement)
                HorizontalDivider(
                    Modifier.padding(start = 62.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }

        ui.error?.let { message ->
            item {
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = NobleWarn,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        item {
            // Provider-agnostic by design: every payment out and receipt in
            // lands in cash_movements whatever its origin.
            Text(
                "Last ${BankingViewModel.WINDOW_DAYS} days. An unreconciled movement has no journal yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            )
        }
    }
}

@Composable
private fun CashMovementRow(movement: CashMovement) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (movement.isMoneyIn) NobleEmeraldSoft else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(34.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (movement.isMoneyIn) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                    contentDescription = if (movement.isMoneyIn) "Money in" else "Money out",
                    tint = if (movement.isMoneyIn) NobleEmerald else NobleSlate,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Column(Modifier.weight(1f)) {
            Text(
                movement.displayName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    formatDate(movement.date),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // journal_id IS NULL is the reconciliation-status source of truth.
                if (movement.isOutstanding) OpenPill("Unreconciled")
                if (movement.status != "posted" && movement.status.isNotEmpty()) {
                    OpenPill(movement.status.replaceFirstChar(Char::uppercase))
                }
            }
        }

        // Server convention: + inflow, − outflow. The Plaid-shaped row this
        // replaced assumed the opposite and rendered every sign backwards.
        Text(
            (if (movement.isMoneyIn) "+" else "–") +
                currencyFormat(abs(movement.amountValue), movement.currency),
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = if (movement.isMoneyIn) NobleEmerald else Color.Unspecified,
        )
    }
}
