package com.nobleledger.mobile.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One account/period cell of `comparison_trial_balance_by_fund`.
 *
 * The server emits a dense 1..12 grid per leaf account, so an account with no
 * activity still has twelve rows. [opening] is carried onto every row;
 * [actual] and [budget] are that PERIOD's amounts, while [closing] is
 * cumulative (`opening + running sum of actual`).
 *
 * Amounts are in BOOK sign: debits positive. Expenses come back positive and
 * revenue negative — the operating statement flips revenue for display.
 */
@Serializable
data class ComparisonTrialBalanceRow(
    val account: Int,
    val child: Int,
    val description: String = "",
    @SerialName("acct_type") val acctType: String = "",
    val period: Int = 0,
    @Serializable(with = FlexibleDoubleSerializer::class) val opening: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val actual: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val budget: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val closing: Double? = null,
) {
    val openingValue: Double get() = opening ?: 0.0
    val actualValue: Double get() = actual ?: 0.0
    val budgetValue: Double get() = budget ?: 0.0
    val closingValue: Double get() = closing ?: 0.0
}

/**
 * Board-set target balance for one fund, from `fund_targets_list`.
 *
 * Funds without a target are simply absent from the list — absence must never
 * be read as a target of zero, which would render the whole balance a surplus.
 *
 * [targetBalance] is deliberately non-null and strict: the column is NOT NULL,
 * so a value that will not read as a number means the shape changed. A target
 * of zero is a MEANINGFUL, different value from no target at all, and quietly
 * turning an unreadable one into either would misreport the fund.
 */
@Serializable
data class FundTarget(
    val id: String,
    val fund: String,
    @SerialName("target_balance")
    @Serializable(with = StrictFlexibleDoubleSerializer::class)
    val targetBalance: Double,
    val notes: String? = null,
    /** A bare `yyyy-MM-dd`, NOT RFC3339. */
    @SerialName("as_of_date") val asOfDate: String? = null,
    @SerialName("updated_by") val updatedBy: String? = null,
)

/**
 * One cash-account balance at an anchor date, per fund, as returned by
 * `GET read_cash_position_history`.
 */
@Serializable
data class CashPositionRow(
    @SerialName("as_of") val asOf: String = "",
    val account: Int = 0,
    val child: Int = 0,
    @SerialName("child_desc") val childDesc: String = "",
    val fund: String = "",
    @Serializable(with = FlexibleDoubleSerializer::class) val balance: Double? = null,
) {
    val balanceValue: Double get() = balance ?: 0.0
}

@Serializable
data class CashPositionResponse(
    val from: String = "",
    val to: String = "",
    val interval: String = "",
    val anchors: List<String> = emptyList(),
    val rows: List<CashPositionRow> = emptyList(),
)
