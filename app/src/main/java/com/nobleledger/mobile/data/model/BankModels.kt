package com.nobleledger.mobile.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LinkTokenResponse(
    @SerialName("link_token") val linkToken: String,
)

@Serializable
data class ExchangeTokenRequest(
    @SerialName("public_token") val publicToken: String,
)

@Serializable
data class CreateLinkTokenRequest(
    @SerialName("item_id") val itemId: String,
)

/**
 * A linked bank account, from `GET list_bank_accounts` — a tenant-scoped
 * `bank_account` row, not Plaid's `AccountBase`.
 */
@Serializable
data class BankAccount(
    val id: String,
    val name: String = "",
    /**
     * GL posting key — matches `gl_journal_detail.child`. Nullable: a freshly
     * linked account has no mapping until someone maps it on the web, and an
     * unmapped account is a normal state rather than an error.
     */
    @SerialName("gl_child") val glChild: Int? = null,
    /** Whether the account is currently linked and syncing. */
    val active: Boolean = false,
    val currency: String? = null,
    val fund: String? = null,
    @SerialName("institution_name") val institutionName: String? = null,
    val mask: String? = null,
    @SerialName("plaid_account_id") val plaidAccountId: String? = null,
    @SerialName("plaid_item_id") val plaidItemId: String? = null,
    val subtype: String? = null,
    /** Balances as last synced from Plaid. */
    @SerialName("balance_current")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val balanceCurrent: Double? = null,
    @SerialName("balance_available")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val balanceAvailable: Double? = null,
    @SerialName("balance_as_of") val balanceAsOf: String? = null,
) {
    val displayName: String
        get() = if (name.isEmpty()) "Account ••${mask.orEmpty()}" else name

    /** Usable as a payment source only once it is mapped to a GL account. */
    val isMapped: Boolean get() = glChild != null
}

/**
 * One row of the `cash_movements` audit log, from
 * `GET cash_movements/by_account/{bank_account_id}`.
 *
 * Provider-agnostic: every payment out and receipt in lands here whatever its
 * origin (Plaid, manual entry, QBO sync).
 */
@Serializable
data class CashMovement(
    val id: String,
    @SerialName("bank_account_id") val bankAccountId: String = "",
    /**
     * Signed in [currency]: **`+` is an inflow, `-` an outflow**. Note this is
     * the opposite of Plaid's convention.
     */
    @Serializable(with = FlexibleDoubleSerializer::class) val amount: Double? = null,
    val currency: String = "USD",
    /** `cash_movements.created_at::date` — when the row entered our system. */
    val date: String = "",
    val status: String = "",
    /** From the reconciled journal's description; null while outstanding. */
    val description: String? = null,
    /** From the reconciled journal's `invoice_no`; null while outstanding. */
    val reference: String? = null,
    @SerialName("journal_id") val journalId: Int? = null,
    @SerialName("party_id") val partyId: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    val amountValue: Double get() = amount ?: 0.0

    /**
     * `journal_id IS NULL` is the reconciliation-status source of truth —
     * there is no separate flag.
     */
    val isOutstanding: Boolean get() = journalId == null

    val isMoneyIn: Boolean get() = amountValue > 0

    val displayName: String
        get() = listOfNotNull(description, reference).firstOrNull { it.isNotEmpty() }
            ?: if (isMoneyIn) "Deposit" else "Withdrawal"
}
