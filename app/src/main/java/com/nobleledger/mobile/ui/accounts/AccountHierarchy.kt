package com.nobleledger.mobile.ui.accounts

import com.nobleledger.mobile.data.model.Account

data class AccountTypeGroup(
    val acctType: String,
    val subTypes: List<SubTypeGroup>,
    val totalBalance: Double,
)

data class SubTypeGroup(
    val subType: String,
    val parentAccounts: List<ParentAccountGroup>,
    val totalBalance: Double,
)

data class ParentAccountGroup(
    val account: Int,
    val description: String,
    val children: List<Account>,
    val totalBalance: Double,
)

private val acctTypeOrder = listOf("asset", "liability", "equity", "revenue", "income", "expense")

private fun acctTypeSortKey(type: String): Int {
    val idx = acctTypeOrder.indexOf(type.lowercase())
    return if (idx == -1) 99 else idx
}

fun buildAccountHierarchy(accounts: List<Account>): List<AccountTypeGroup> =
    accounts
        .groupBy { (it.acctType ?: "Other").lowercase() }
        .map { (acctType, accts) ->
            val subTypes = buildSubTypeGroups(accts)
            AccountTypeGroup(
                acctType = acctType,
                subTypes = subTypes,
                totalBalance = subTypes.sumOf { it.totalBalance },
            )
        }
        .sortedBy { acctTypeSortKey(it.acctType) }

private fun buildSubTypeGroups(accounts: List<Account>): List<SubTypeGroup> =
    accounts
        .groupBy { it.subType ?: "General" }
        .map { (subType, subAccts) ->
            val parents = buildParentGroups(subAccts)
            SubTypeGroup(
                subType = subType,
                parentAccounts = parents,
                totalBalance = parents.sumOf { it.totalBalance },
            )
        }
        .sortedBy { it.parentAccounts.firstOrNull()?.account ?: 0 }

private fun buildParentGroups(accounts: List<Account>): List<ParentAccountGroup> =
    accounts
        .groupBy { it.account }
        .map { (parentAcct, children) ->
            val sorted = children.sortedBy { it.child }
            val parentDesc = sorted.firstOrNull { it.parentAccount == true }?.description
                ?: sorted.firstOrNull()?.description
                ?: "Account $parentAcct"
            ParentAccountGroup(
                account = parentAcct,
                description = parentDesc,
                children = sorted,
                totalBalance = sorted.mapNotNull { it.balance }.sum(),
            )
        }
        .sortedBy { it.account }
