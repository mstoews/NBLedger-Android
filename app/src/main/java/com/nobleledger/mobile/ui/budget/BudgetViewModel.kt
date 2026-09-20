package com.nobleledger.mobile.ui.budget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.BudgetRepository
import com.nobleledger.mobile.domain.BudgetReport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class BudgetTab(val label: String) {
    Overview("Overview"),
    Analysis("Analysis"),
    Forecast("Forecast"),
}

data class BudgetUiState(
    val report: BudgetReport? = null,
    val tab: BudgetTab = BudgetTab.Overview,
    val isLoading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class BudgetViewModel @Inject constructor(
    private val budget: BudgetRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(BudgetUiState())
    val ui: StateFlow<BudgetUiState> = _ui.asStateFlow()

    init {
        load()
    }

    fun setTab(tab: BudgetTab) = _ui.update { it.copy(tab = tab) }

    fun load() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching { budget.report() }
                .onSuccess { report -> _ui.update { it.copy(report = report, isLoading = false) } }
                .onFailure { error ->
                    _ui.update { it.copy(isLoading = false, error = error.userMessage()) }
                }
        }
    }
}
