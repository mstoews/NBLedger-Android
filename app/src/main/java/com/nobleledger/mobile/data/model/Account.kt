package com.nobleledger.mobile.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Chart-of-accounts entry. Mirrors `Account` in APIService.swift.
 *
 * `pgtype.Numeric` fields use [FlexibleDoubleSerializer] so they round-trip
 * correctly whether the server sends a JSON number or a JSON string.
 */
@Serializable
data class Account(
    val id: Int,
    val account: Int,
    val child: Int,
    @SerialName("parent_account") val parentAccount: Boolean? = null,
    @SerialName("acct_type") val acctType: String? = null,
    @SerialName("sub_type") val subType: String? = null,
    val description: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val balance: Double? = null,
    val comments: String? = null,
    val status: String? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
    @SerialName("update_date") val updateDate: String? = null,
    @SerialName("update_user") val updateUser: String? = null,
    // Periods 1..12
    @Serializable(with = FlexibleDoubleSerializer::class) val period1: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val period2: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val period3: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val period4: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val period5: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val period6: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val period7: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val period8: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val period9: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val period10: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val period11: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val period12: Double? = null,
    // Previous 1..12
    @Serializable(with = FlexibleDoubleSerializer::class) val previous1: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val previous2: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val previous3: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val previous4: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val previous5: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val previous6: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val previous7: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val previous8: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val previous9: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val previous10: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val previous11: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val previous12: Double? = null,
    // Budget 1..12
    @Serializable(with = FlexibleDoubleSerializer::class) val budget1: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val budget2: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val budget3: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val budget4: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val budget5: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val budget6: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val budget7: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val budget8: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val budget9: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val budget10: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val budget11: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val budget12: Double? = null,
    @SerialName("openingBalance")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val openingBalance: Double? = null,
) {
    val displayName: String get() = description ?: "Account $account"
    val accountCode: String get() = account.toString()
}
