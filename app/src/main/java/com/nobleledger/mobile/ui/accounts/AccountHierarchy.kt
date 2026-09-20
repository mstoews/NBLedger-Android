package com.nobleledger.mobile.ui.accounts

import com.nobleledger.mobile.data.model.Account

/**
 * Two tiers: account type, then the parent account number.
 *
 * There used to be a sub-type tier between them, but no account read exposes a
 * sub-type: `gl_accounts` has no such column (`gl_sub_type` is a standalone
 * lookup table with no link to an account), so every account fell into a
 * single "General" bucket and the tier rendered one meaningless row per group.
 * Restoring it needs a server-side schema change, not a client fix.
 */
data class AccountTypeGroup(
    val acctType: String,
    val parentAccounts: List<ParentAccountGroup>,
    val totalBalance: Double,
)

data class ParentAccountGroup(
    val account: Int,
    val description: String,
    val children: List<Account>,
    val totalBalance: Double,
)

private val ACCT_TYPE_ORDER =
    listOf("asset", "liability", "equity", "revenue", "income", "expense")

private fun acctTypeSortKey(type: String): Int =
    ACCT_TYPE_ORDER.indexOf(type.lowercase()).takeIf { it >= 0 } ?: 99

fun buildAccountHierarchy(accounts: List<Account>): List<AccountTypeGroup> =
    accounts
        .groupBy { (it.acctType ?: "Other").lowercase() }
        .map { (acctType, group) ->
            val parents = buildParentGroups(group)
            AccountTypeGroup(
                acctType = acctType,
                parentAccounts = parents,
                totalBalance = parents.sumOf { it.totalBalance },
            )
        }
        .sortedBy { acctTypeSortKey(it.acctType) }

private fun buildParentGroups(accounts: List<Account>): List<ParentAccountGroup> =
    accounts
        .groupBy { it.account }
        .map { (parentAccount, children) ->
            val sorted = children.sortedBy { it.child }
            ParentAccountGroup(
                account = parentAccount,
                // The group name used to come from a header row (child = 0,
                // parent_account = true). Those rows were deleted server-side
                // and parent_account normalised to uniformly false, so that
                // lookup could never match again and silently fell through to
                // this same first-child description. Asking directly is honest
                // about what is available.
                description = sorted.firstOrNull()?.description ?: "Account $parentAccount",
                children = sorted,
                totalBalance = sorted.sumOf { it.balance ?: 0.0 },
            )
        }
        .sortedBy { it.account }
