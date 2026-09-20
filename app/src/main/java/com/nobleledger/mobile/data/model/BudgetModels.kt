package com.nobleledger.mobile.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One account's 12 monthly budgets for a fund, as returned by
 * `GET read_budget_accounts?fund=` (raw / credit-natured values).
 *
 * The server stores budgets credit-natured: revenue is negative. The editor
 * works in display space (everything positive) and flips back on save.
 */
@Serializable
data class BudgetAccount(
    val child: Int,
    val account: Int,
    @SerialName("acct_type") val acctType: String = "",
    val description: String = "",
    @SerialName("budget_1") @Serializable(with = FlexibleDoubleSerializer::class) val b1: Double? = null,
    @SerialName("budget_2") @Serializable(with = FlexibleDoubleSerializer::class) val b2: Double? = null,
    @SerialName("budget_3") @Serializable(with = FlexibleDoubleSerializer::class) val b3: Double? = null,
    @SerialName("budget_4") @Serializable(with = FlexibleDoubleSerializer::class) val b4: Double? = null,
    @SerialName("budget_5") @Serializable(with = FlexibleDoubleSerializer::class) val b5: Double? = null,
    @SerialName("budget_6") @Serializable(with = FlexibleDoubleSerializer::class) val b6: Double? = null,
    @SerialName("budget_7") @Serializable(with = FlexibleDoubleSerializer::class) val b7: Double? = null,
    @SerialName("budget_8") @Serializable(with = FlexibleDoubleSerializer::class) val b8: Double? = null,
    @SerialName("budget_9") @Serializable(with = FlexibleDoubleSerializer::class) val b9: Double? = null,
    @SerialName("budget_10") @Serializable(with = FlexibleDoubleSerializer::class) val b10: Double? = null,
    @SerialName("budget_11") @Serializable(with = FlexibleDoubleSerializer::class) val b11: Double? = null,
    @SerialName("budget_12") @Serializable(with = FlexibleDoubleSerializer::class) val b12: Double? = null,
) {
    /** 12 raw values, Jan…Dec. */
    val monthly: List<Double>
        get() = listOf(b1, b2, b3, b4, b5, b6, b7, b8, b9, b10, b11, b12).map { it ?: 0.0 }

    val isRevenue: Boolean
        get() = acctType.lowercase().let { it == "revenue" || it == "income" }

    val isExpense: Boolean get() = acctType.lowercase() == "expense"

    val displayDescription: String
        get() = description.ifEmpty { "Account $child" }
}

/**
 * `POST /set_budget_amts` body — overwrites the 12 monthly BUDGET rows for one
 * (account, child, fund). Year is derived server-side.
 */
@Serializable
data class SetBudgetAmtsRequest(
    val account: Int,
    val child: Int,
    val fund: String,
    @SerialName("budget_1") val b1: Double,
    @SerialName("budget_2") val b2: Double,
    @SerialName("budget_3") val b3: Double,
    @SerialName("budget_4") val b4: Double,
    @SerialName("budget_5") val b5: Double,
    @SerialName("budget_6") val b6: Double,
    @SerialName("budget_7") val b7: Double,
    @SerialName("budget_8") val b8: Double,
    @SerialName("budget_9") val b9: Double,
    @SerialName("budget_10") val b10: Double,
    @SerialName("budget_11") val b11: Double,
    @SerialName("budget_12") val b12: Double,
) {
    companion object {
        /** Builds the request from a 12-long raw (credit-natured) month list. */
        fun of(account: Int, child: Int, fund: String, monthly: List<Double>): SetBudgetAmtsRequest {
            val m = List(12) { monthly.getOrElse(it) { 0.0 } }
            return SetBudgetAmtsRequest(
                account = account, child = child, fund = fund,
                b1 = m[0], b2 = m[1], b3 = m[2], b4 = m[3], b5 = m[4], b6 = m[5],
                b7 = m[6], b8 = m[7], b9 = m[8], b10 = m[9], b11 = m[10], b12 = m[11],
            )
        }
    }
}
