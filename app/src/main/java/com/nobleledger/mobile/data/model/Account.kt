package com.nobleledger.mobile.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Chart-of-accounts entry with balances. Mirrors `Account` in APIService.swift.
 *
 * Served by `/account_balances`, which aggregates the authoritative
 * gl_account_amts store across all funds — `/account_list` is the bare catalog
 * whose balance/period columns are always 0.
 *
 * There is no `sub_type`: gl_accounts has no such column (gl_sub_type is a
 * standalone lookup with no link to an account), so the server never sends one.
 *
 * `pgtype.Numeric` fields use [FlexibleDoubleSerializer] so they round-trip
 * whether the server sends a JSON number or a JSON string.
 */
@Serializable
data class Account(
    val id: String,
    val account: Int,
    val child: Int,
    @SerialName("parent_account") val parentAccount: Boolean? = null,
    @SerialName("acct_type") val acctType: String? = null,
    val description: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val balance: Double? = null,
    val comments: String? = null,
    val status: String? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
    @SerialName("update_date") val updateDate: String? = null,
    @SerialName("update_user") val updateUser: String? = null,
    // Periods 1..12 — current-year actual
    @SerialName("period_1") @Serializable(with = FlexibleDoubleSerializer::class) val period1: Double? = null,
    @SerialName("period_2") @Serializable(with = FlexibleDoubleSerializer::class) val period2: Double? = null,
    @SerialName("period_3") @Serializable(with = FlexibleDoubleSerializer::class) val period3: Double? = null,
    @SerialName("period_4") @Serializable(with = FlexibleDoubleSerializer::class) val period4: Double? = null,
    @SerialName("period_5") @Serializable(with = FlexibleDoubleSerializer::class) val period5: Double? = null,
    @SerialName("period_6") @Serializable(with = FlexibleDoubleSerializer::class) val period6: Double? = null,
    @SerialName("period_7") @Serializable(with = FlexibleDoubleSerializer::class) val period7: Double? = null,
    @SerialName("period_8") @Serializable(with = FlexibleDoubleSerializer::class) val period8: Double? = null,
    @SerialName("period_9") @Serializable(with = FlexibleDoubleSerializer::class) val period9: Double? = null,
    @SerialName("period_10") @Serializable(with = FlexibleDoubleSerializer::class) val period10: Double? = null,
    @SerialName("period_11") @Serializable(with = FlexibleDoubleSerializer::class) val period11: Double? = null,
    @SerialName("period_12") @Serializable(with = FlexibleDoubleSerializer::class) val period12: Double? = null,
    // Previous 1..12 — prior-year actual
    @SerialName("previous_1") @Serializable(with = FlexibleDoubleSerializer::class) val previous1: Double? = null,
    @SerialName("previous_2") @Serializable(with = FlexibleDoubleSerializer::class) val previous2: Double? = null,
    @SerialName("previous_3") @Serializable(with = FlexibleDoubleSerializer::class) val previous3: Double? = null,
    @SerialName("previous_4") @Serializable(with = FlexibleDoubleSerializer::class) val previous4: Double? = null,
    @SerialName("previous_5") @Serializable(with = FlexibleDoubleSerializer::class) val previous5: Double? = null,
    @SerialName("previous_6") @Serializable(with = FlexibleDoubleSerializer::class) val previous6: Double? = null,
    @SerialName("previous_7") @Serializable(with = FlexibleDoubleSerializer::class) val previous7: Double? = null,
    @SerialName("previous_8") @Serializable(with = FlexibleDoubleSerializer::class) val previous8: Double? = null,
    @SerialName("previous_9") @Serializable(with = FlexibleDoubleSerializer::class) val previous9: Double? = null,
    @SerialName("previous_10") @Serializable(with = FlexibleDoubleSerializer::class) val previous10: Double? = null,
    @SerialName("previous_11") @Serializable(with = FlexibleDoubleSerializer::class) val previous11: Double? = null,
    @SerialName("previous_12") @Serializable(with = FlexibleDoubleSerializer::class) val previous12: Double? = null,
    // Budget 1..12 — planned
    @SerialName("budget_1") @Serializable(with = FlexibleDoubleSerializer::class) val budget1: Double? = null,
    @SerialName("budget_2") @Serializable(with = FlexibleDoubleSerializer::class) val budget2: Double? = null,
    @SerialName("budget_3") @Serializable(with = FlexibleDoubleSerializer::class) val budget3: Double? = null,
    @SerialName("budget_4") @Serializable(with = FlexibleDoubleSerializer::class) val budget4: Double? = null,
    @SerialName("budget_5") @Serializable(with = FlexibleDoubleSerializer::class) val budget5: Double? = null,
    @SerialName("budget_6") @Serializable(with = FlexibleDoubleSerializer::class) val budget6: Double? = null,
    @SerialName("budget_7") @Serializable(with = FlexibleDoubleSerializer::class) val budget7: Double? = null,
    @SerialName("budget_8") @Serializable(with = FlexibleDoubleSerializer::class) val budget8: Double? = null,
    @SerialName("budget_9") @Serializable(with = FlexibleDoubleSerializer::class) val budget9: Double? = null,
    @SerialName("budget_10") @Serializable(with = FlexibleDoubleSerializer::class) val budget10: Double? = null,
    @SerialName("budget_11") @Serializable(with = FlexibleDoubleSerializer::class) val budget11: Double? = null,
    @SerialName("budget_12") @Serializable(with = FlexibleDoubleSerializer::class) val budget12: Double? = null,
    @SerialName("opening_balance")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val openingBalance: Double? = null,
) {
    val displayName: String get() = description ?: "Account $account"
    val accountCode: String get() = account.toString()

    /** [Jan…Dec] planned budget, nulls coalesced to 0. */
    val monthlyBudget: List<Double>
        get() = listOf(
            budget1, budget2, budget3, budget4, budget5, budget6,
            budget7, budget8, budget9, budget10, budget11, budget12,
        ).map { it ?: 0.0 }

    /** [Jan…Dec] current-year actual (booked activity), nulls coalesced to 0. */
    val monthlyActual: List<Double>
        get() = listOf(
            period1, period2, period3, period4, period5, period6,
            period7, period8, period9, period10, period11, period12,
        ).map { it ?: 0.0 }

    /** [Jan…Dec] prior-year actual, nulls coalesced to 0. */
    val monthlyPrevious: List<Double>
        get() = listOf(
            previous1, previous2, previous3, previous4, previous5, previous6,
            previous7, previous8, previous9, previous10, previous11, previous12,
        ).map { it ?: 0.0 }

    /** Case-normalised type test — the catalog casing drifts (REVENUE vs Revenue). */
    val isRevenueAccount: Boolean
        get() = acctType?.lowercase().let { it == "revenue" || it == "income" }

    val isExpenseAccount: Boolean
        get() = acctType?.lowercase() == "expense"
}
