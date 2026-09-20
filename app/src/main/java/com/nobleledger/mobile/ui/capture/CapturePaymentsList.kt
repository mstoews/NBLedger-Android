package com.nobleledger.mobile.ui.capture

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.AgingBill
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.LedgerRepository
import com.nobleledger.mobile.data.repository.PayablesRepository
import com.nobleledger.mobile.ui.common.CenteredLoader
import com.nobleledger.mobile.ui.common.EmptyView
import com.nobleledger.mobile.ui.common.ErrorView
import com.nobleledger.mobile.ui.common.MoneyText
import com.nobleledger.mobile.ui.common.OpenPill
import com.nobleledger.mobile.ui.common.SuccessPill
import com.nobleledger.mobile.util.currencyFormat
import com.nobleledger.mobile.util.formatDate
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CapturePaymentsUiState(
    val bills: List<AgingBill> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
)

/**
 * The capture flow's Payments tab. Lists AP bills from the aging read — the
 * `ap_transactions` list it used to show was deleted server-side.
 */
@HiltViewModel
class CapturePaymentsViewModel @Inject constructor(
    private val payables: PayablesRepository,
    private val ledger: LedgerRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(CapturePaymentsUiState())
    val ui: StateFlow<CapturePaymentsUiState> = _ui.asStateFlow()

    init {
        load()
    }

    fun load() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val year = ledger.currentFiscalYear()
            runCatching { payables.agingBills(periodYear = year, status = "ALL") }
                .onSuccess { bills -> _ui.update { it.copy(bills = bills, isLoading = false) } }
                .onFailure { error ->
                    _ui.update { it.copy(isLoading = false, error = error.userMessage()) }
                }
        }
    }
}

@Composable
fun CapturePaymentsList(vm: CapturePaymentsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()

    when {
        ui.isLoading && ui.bills.isEmpty() -> CenteredLoader("Loading payments…")

        ui.error != null && ui.bills.isEmpty() -> ErrorView(ui.error!!, onRetry = vm::load)

        ui.bills.isEmpty() -> EmptyView(Icons.Filled.CreditCard, "No payments found.")

        else -> LazyColumn(Modifier.fillMaxSize()) {
            items(ui.bills, key = { it.journalId }) { bill ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            bill.description,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (bill.vendorId.isNotEmpty()) {
                                Text(
                                    bill.vendorId,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            // Settlement state, not the GL lifecycle.
                            if (bill.isPaid) SuccessPill("PAID") else OpenPill("OPEN")
                            if (bill.transactionDate.isNotEmpty()) {
                                Text(
                                    formatDate(bill.transactionDate),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    Column(horizontalAlignment = Alignment.End) {
                        MoneyText(bill.amountValue)
                        if (bill.remainderValue > 0 && bill.remainderValue != bill.amountValue) {
                            Text(
                                "${currencyFormat(bill.remainderValue)} due",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}
