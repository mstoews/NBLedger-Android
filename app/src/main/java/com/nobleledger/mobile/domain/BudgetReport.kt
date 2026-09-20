package com.nobleledger.mobile.domain

import com.nobleledger.mobile.data.model.Account
import kotlin.math.abs

/**
 * Budget derivation layer — the counterpart to noble-web's BudgetStore. It
 * rolls the per-account monthly buckets that `/account_balances` already
 * returns (budget_1..12, period_1..12, previous_1..12) into the YTD / variance
 * / year-end figures the budget screens render. No extra network calls: the
 * enriched account rows are the single source.
 *
 * Revenue accounts are credit-stored (raw sums read negative) and are
 * sign-flipped to display-positive here. Expenses pass through positive.
 */

/** One month's actual vs budget, already sign-normalised. */
data class BudgetMonthPoint(
    val month: Int, // 1…12
    val actual: Double,
    val budget: Double,
) {
    val label: String get() = BudgetReport.MONTH_LABELS[month - 1]
}

/** A single GL account rolled up for the analysis / forecast grids. */
data class BudgetLine(
    val child: Int,
    val account: Int,
    val description: String,
    val isRevenue: Boolean,
    val monthly: List<BudgetMonthPoint>,
    val ytdActual: Double,
    val ytdBudget: Double,
    val fullYearBudget: Double,
    /** Elapsed months' actual plus remaining months' budget. */
    val yearEndProjection: Double,
) {
    val ytdVariance: Double get() = ytdActual - ytdBudget
    val yearEndVariance: Double get() = yearEndProjection - fullYearBudget

    /** % over/under YTD budget, signed (positive = actual above budget). */
    val ytdVariancePct: Double
        get() = if (ytdBudget == 0.0) 0.0 else (ytdActual - ytdBudget) / abs(ytdBudget) * 100

    /** Favourable = revenue above plan, or expense below plan. */
    val ytdFavorable: Boolean get() = if (isRevenue) ytdVariance >= 0 else ytdVariance <= 0
    val yearEndFavorable: Boolean get() = if (isRevenue) yearEndVariance >= 0 else yearEndVariance <= 0
}

/** A description-grouped slice for the expense-distribution chart. */
data class BudgetCategory(
    val name: String,
    val actual: Double,
    val budget: Double,
)

/** The fully-derived budget picture for one fiscal year. */
data class BudgetReport(
    val year: Int,
    /** Completed months (1…12); YTD sums cover months 1…monthsElapsed. */
    val monthsElapsed: Int,
    val revenueLines: List<BudgetLine>,
    val expenseLines: List<BudgetLine>,
    val revenueMonthly: List<BudgetMonthPoint>,
    val expenseMonthly: List<BudgetMonthPoint>,
    val cashFlowMonthly: List<BudgetMonthPoint>,
    val expenseCategories: List<BudgetCategory>,
    val totalRevenueYTD: Double,
    val totalRevenueBudgetYTD: Double,
    val totalExpenseYTD: Double,
    val totalExpenseBudgetYTD: Double,
    val projectedRevenue: Double,
    val projectedExpense: Double,
    val fullYearRevenueBudget: Double,
    val fullYearExpenseBudget: Double,
) {
    val netCashFlowYTD: Double get() = totalRevenueYTD - totalExpenseYTD
    val netCashFlowBudgetYTD: Double get() = totalRevenueBudgetYTD - totalExpenseBudgetYTD
    val projectedNet: Double get() = projectedRevenue - projectedExpense
    val fullYearBudgetNet: Double get() = fullYearRevenueBudget - fullYearExpenseBudget

    /** The label of the last completed month, for "YTD through …" captions. */
    val throughMonthLabel: String get() = MONTH_LABELS[monthsElapsed.coerceIn(1, 12) - 1]

    companion object {
        val MONTH_LABELS = listOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
        )

        fun build(accounts: List<Account>, year: Int, monthsElapsed: Int): BudgetReport {
            val elapsed = monthsElapsed.coerceIn(1, 12)

            val revenueLines = makeLines(accounts.filter { it.isRevenueAccount }, true, elapsed)
            val expenseLines = makeLines(accounts.filter { it.isExpenseAccount }, false, elapsed)

            val revenueMonthly = aggregate(revenueLines)
            val expenseMonthly = aggregate(expenseLines)
            val cashFlowMonthly = revenueMonthly.zip(expenseMonthly) { rev, exp ->
                BudgetMonthPoint(rev.month, rev.actual - exp.actual, rev.budget - exp.budget)
            }

            fun ytdActual(points: List<BudgetMonthPoint>) = points.take(elapsed).sumOf { it.actual }
            fun ytdBudget(points: List<BudgetMonthPoint>) = points.take(elapsed).sumOf { it.budget }

            return BudgetReport(
                year = year,
                monthsElapsed = elapsed,
                revenueLines = revenueLines.sortedByDescending { it.ytdActual },
                expenseLines = expenseLines.sortedByDescending { it.ytdActual },
                revenueMonthly = revenueMonthly,
                expenseMonthly = expenseMonthly,
                cashFlowMonthly = cashFlowMonthly,
                expenseCategories = categories(expenseLines, topN = 8),
                totalRevenueYTD = ytdActual(revenueMonthly),
                totalRevenueBudgetYTD = ytdBudget(revenueMonthly),
                totalExpenseYTD = ytdActual(expenseMonthly),
                totalExpenseBudgetYTD = ytdBudget(expenseMonthly),
                projectedRevenue = revenueLines.sumOf { it.yearEndProjection },
                projectedExpense = expenseLines.sumOf { it.yearEndProjection },
                fullYearRevenueBudget = revenueLines.sumOf { it.fullYearBudget },
                fullYearExpenseBudget = expenseLines.sumOf { it.fullYearBudget },
            )
        }

        private fun makeLines(
            accounts: List<Account>,
            isRevenue: Boolean,
            elapsed: Int,
        ): List<BudgetLine> {
            val sign = if (isRevenue) -1.0 else 1.0
            return accounts.map { acct ->
                val actual = acct.monthlyActual.map { flip(it, sign) }
                val budget = acct.monthlyBudget.map { flip(it, sign) }
                BudgetLine(
                    child = acct.child,
                    account = acct.account,
                    description = acct.displayName,
                    isRevenue = isRevenue,
                    monthly = List(12) { BudgetMonthPoint(it + 1, actual[it], budget[it]) },
                    ytdActual = actual.take(elapsed).sum(),
                    ytdBudget = budget.take(elapsed).sum(),
                    fullYearBudget = budget.sum(),
                    // Elapsed months use actuals; remaining months fall back to budget.
                    yearEndProjection = (0 until 12).sumOf { if (it < elapsed) actual[it] else budget[it] },
                )
            }
        }

        private fun aggregate(lines: List<BudgetLine>): List<BudgetMonthPoint> =
            List(12) { i ->
                BudgetMonthPoint(
                    month = i + 1,
                    actual = lines.sumOf { it.monthly[i].actual },
                    budget = lines.sumOf { it.monthly[i].budget },
                )
            }

        /**
         * Group lines by description, keep the top N by actual, collapse the
         * tail into "Other". Only positive-actual categories are charted.
         */
        private fun categories(lines: List<BudgetLine>, topN: Int): List<BudgetCategory> {
            val rolled = lines.groupBy { it.description }
                .map { (name, group) ->
                    BudgetCategory(
                        name = name,
                        actual = group.sumOf { it.ytdActual },
                        budget = group.sumOf { it.ytdBudget },
                    )
                }
                .filter { it.actual > 0 }
                .sortedByDescending { it.actual }

            if (rolled.size <= topN) return rolled
            val tail = rolled.drop(topN)
            return rolled.take(topN) + BudgetCategory(
                name = "Other",
                actual = tail.sumOf { it.actual },
                budget = tail.sumOf { it.budget },
            )
        }

        /**
         * Flip then normalise: `-1 * 0` yields IEEE -0.0, which renders as
         * "-$0.00".
         */
        internal fun flip(value: Double, sign: Double): Double {
            val flipped = value * sign
            return if (flipped == 0.0) 0.0 else flipped
        }
    }
}
