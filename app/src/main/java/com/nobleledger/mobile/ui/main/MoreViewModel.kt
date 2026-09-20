package com.nobleledger.mobile.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.auth.AuthStore
import com.nobleledger.mobile.data.repository.AuthRepository
import com.nobleledger.mobile.data.repository.LedgerRepository
import com.nobleledger.mobile.data.repository.PayablesRepository
import com.nobleledger.mobile.data.repository.PaymentsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class MoreUiState(
    val userName: String = "",
    val userEmail: String = "",
    val companyName: String = "",
    val role: String? = null,
    val title: String? = null,
    /** Null until the first read lands, so subtitles can stay generic. */
    val signOffCount: Int? = null,
    val signOffAmount: Double = 0.0,
    val confirmCount: Int? = null,
    val confirmAmount: Double = 0.0,
    val openJournalCount: Int? = null,
    val openJournalAmount: Double = 0.0,
)

@HiltViewModel
class MoreViewModel @Inject constructor(
    private val authStore: AuthStore,
    private val auth: AuthRepository,
    private val ledger: LedgerRepository,
    private val payables: PayablesRepository,
    private val payments: PaymentsRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(MoreUiState())
    val ui: StateFlow<MoreUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            authStore.session.collect { session ->
                _ui.update {
                    it.copy(
                        userName = session.userName,
                        userEmail = session.userEmail,
                        companyName = session.companyName,
                    )
                }
            }
        }
        refresh()
    }

    /**
     * Sequential reads, matching the iOS convention. Each is best-effort: the
     * hub must still render its rows when one count cannot be had.
     */
    fun refresh() {
        viewModelScope.launch {
            val year = ledger.currentFiscalYear()

            runCatching { payables.agingBills(periodYear = year, status = "ALL") }
                .onSuccess { bills ->
                    val awaiting = bills.filter { it.awaitsSignOff }
                    _ui.update { state ->
                        state.copy(
                            signOffCount = awaiting.size,
                            signOffAmount = awaiting.sumOf { it.amountValue },
                        )
                    }
                }

            // Unposted AP payments the web has raised. A 90-day window matches
            // what the confirmation screen itself loads.
            val today = LocalDate.now()
            runCatching { payments.awaitingConfirmation(today.minusDays(90), today) }
                .onSuccess { pending ->
                    _ui.update { state ->
                        state.copy(
                            confirmCount = pending.size,
                            confirmAmount = pending.sumOf { it.amount ?: 0.0 },
                        )
                    }
                }

            runCatching { ledger.journalHeaders() }
                .onSuccess { journals ->
                    val open = journals.filter { it.status == "OPEN" && it.booked != true }
                    _ui.update { state ->
                        state.copy(
                            openJournalCount = open.size,
                            openJournalAmount = open.sumOf { it.amount ?: 0.0 },
                        )
                    }
                }

            runCatching { auth.profile() }.getOrNull()?.let { profile ->
                _ui.update { it.copy(role = profile.role, title = profile.title) }
                authStore.saveProfile(
                    userName = profile.bestDisplayName,
                    userEmail = profile.email.orEmpty(),
                    companyName = profile.company.orEmpty(),
                )
            }
        }
    }
}
