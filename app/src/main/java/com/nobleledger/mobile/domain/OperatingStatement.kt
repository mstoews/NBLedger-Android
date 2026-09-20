package com.nobleledger.mobile.domain

import com.nobleledger.mobile.data.model.ComparisonTrialBalanceRow
import kotlin.math.abs

/**
 * Which column set is on screen. A phone cannot show month and year-to-date
 * side by side without shrinking the numbers past reading — so it shows one at
 * a time.
 */
enum class StatementSpan(val label: String) {
    Month("Month"),
    YearToDate("YTD"),
}

/**
 * One account line of the statement, already in display sign.
 *
 * The wire is in BOOK sign (debits positive), so revenue arrives negative. A
 * financial statement shows revenue positive, and a reader who sees
 * "Revenue −11,541" reasonably concludes income was negative. Flipping once,
 * here, keeps every downstream sum and comparison in one convention.
 */
data class OperatingStatementRow(
    val account: Int,
    val child: Int,
    val description: String,
    val acctType: String,
    val actual: Double,
    val budget: Double,
) {
    val isRevenue: Boolean get() = acctType.uppercase() == "REVENUE"

    /**
     * Positive means better than budget, for both halves of the statement —
     * which is not the same arithmetic on each side. Under-spending an expense
     * is favourable; under-earning revenue is not.
     */
    val variance: Double get() = if (isRevenue) actual - budget else budget - actual

    /**
     * Null when there is no budget to compare against. A budget of zero
     * against real spend is not "100% over" — it means nobody set one, and
     * saying otherwise invents a number the board might act on.
     */
    val variancePercent: Double?
        get() = if (budget == 0.0) null else variance / abs(budget) * 100

    val isAdverse: Boolean get() = variance < 0
    val hasBudget: Boolean get() = budget != 0.0
}

/** The statement for one fund, one period. */
data class OperatingStatement(val rows: List<OperatingStatementRow>) {

    val revenue: List<OperatingStatementRow> get() = rows.filter { it.isRevenue }
    val expenses: List<OperatingStatementRow> get() = rows.filter { !it.isRevenue }

    val revenueActual: Double get() = revenue.sumOf { it.actual }
    val revenueBudget: Double get() = revenue.sumOf { it.budget }
    val expenseActual: Double get() = expenses.sumOf { it.actual }
    val expenseBudget: Double get() = expenses.sumOf { it.budget }

    val netActual: Double get() = revenueActual - expenseActual
    val netBudget: Double get() = revenueBudget - expenseBudget
    val netVariance: Double get() = netActual - netBudget

    /**
     * No budget anywhere on the statement. Distinct from a budget of zero:
     * this is "nobody set one", and the view says so rather than rendering
     * every line as fully over budget.
     */
    val hasNoBudget: Boolean get() = rows.none { it.hasBudget }

    companion object {
        /**
         * Builds the statement from the raw grid.
         *
         * Only revenue and expense accounts belong here — an operating
         * statement is a flow report, and including the balance sheet would
         * double-count the same money. That filter is load-bearing in this
         * data: the budget currently loaded in some tenants sits entirely on
         * balance-sheet accounts, and summing everything would show a healthy
         * budget that has nothing to do with operations.
         */
        fun build(
            grid: List<ComparisonTrialBalanceRow>,
            upToPeriod: Int,
            span: StatementSpan,
        ): OperatingStatement {
            val periods = if (span == StatementSpan.Month) {
                upToPeriod..upToPeriod
            } else {
                1..maxOf(upToPeriod, 1)
            }

            val byAccount = LinkedHashMap<Int, OperatingStatementRow>()
            for (cell in grid) {
                if (cell.period !in periods) continue
                val type = cell.acctType.uppercase()
                if (type != "REVENUE" && type != "EXPENSE") continue

                // Book sign -> display sign, once.
                val sign = if (type == "REVENUE") -1.0 else 1.0
                val existing = byAccount[cell.child]
                byAccount[cell.child] = OperatingStatementRow(
                    account = cell.account,
                    child = cell.child,
                    description = cell.description,
                    acctType = type,
                    actual = (existing?.actual ?: 0.0) + cell.actualValue * sign,
                    budget = (existing?.budget ?: 0.0) + cell.budgetValue * sign,
                )
            }

            // Anything with neither activity nor budget is noise on a phone:
            // the grid is dense, so most accounts have twelve empty rows.
            val rows = byAccount.values
                .filter { it.actual != 0.0 || it.budget != 0.0 }
                // Worst variance first — this is read to find what went wrong.
                .sortedBy { it.variance }

            return OperatingStatement(rows)
        }
    }
}
