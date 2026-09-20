package com.nobleledger.mobile.domain

import com.nobleledger.mobile.data.model.ComparisonTrialBalanceRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * The accounting in the operating statement: sign convention, what counts as
 * favourable, and what gets left out. These are the parts a board would act
 * on, and the parts that are wrong in a way nobody notices.
 */
class OperatingStatementTest {

    private fun cell(
        child: Int,
        type: String,
        period: Int,
        actual: Double = 0.0,
        budget: Double = 0.0,
        account: Int = 5000,
    ) = ComparisonTrialBalanceRow(
        account = account,
        child = child,
        description = "Account",
        acctType = type,
        period = period,
        opening = 0.0,
        actual = actual,
        budget = budget,
        closing = 0.0,
    )

    // ─── Sign ─────────────────────────────────────────────────────────────

    @Test
    fun `revenue is flipped out of book sign`() {
        // The wire is debits-positive, so revenue arrives NEGATIVE. Shown as
        // it arrives, a board reads "Revenue -11,541" as income being negative.
        val statement = OperatingStatement.build(
            grid = listOf(
                cell(4000, "REVENUE", period = 9, actual = -11_541.50, budget = -12_000.0),
                cell(5010, "EXPENSE", period = 9, actual = 788.90, budget = 700.0),
            ),
            upToPeriod = 9,
            span = StatementSpan.Month,
        )

        assertEquals(11_541.50, statement.revenueActual, 0.001)
        assertEquals(12_000.0, statement.revenueBudget, 0.001)
        assertEquals(788.90, statement.expenseActual, 0.001)
        assertEquals(11_541.50 - 788.90, statement.netActual, 0.001)
    }

    // ─── Favourable is not the same arithmetic on each side ───────────────

    @Test
    fun `under-spending is favourable and under-earning is not`() {
        val statement = OperatingStatement.build(
            grid = listOf(
                cell(5010, "EXPENSE", period = 9, actual = 700.0, budget = 1_000.0),
                cell(4000, "REVENUE", period = 9, actual = -9_000.0, budget = -10_000.0),
            ),
            upToPeriod = 9,
            span = StatementSpan.Month,
        )

        // Under budget on an expense is money saved.
        val expense = statement.expenses.single()
        assertEquals(300.0, expense.variance, 0.001)
        assertFalse(expense.isAdverse)

        // Under budget on revenue is money missing — the same sign of
        // difference, the opposite meaning.
        val revenue = statement.revenue.single()
        assertEquals(-1_000.0, revenue.variance, 0.001)
        assertTrue(revenue.isAdverse)
    }

    @Test
    fun `over-spending is adverse`() {
        val row = OperatingStatement.build(
            grid = listOf(cell(5020, "EXPENSE", period = 9, actual = 1_200.0, budget = 1_000.0)),
            upToPeriod = 9,
            span = StatementSpan.Month,
        ).rows.single()

        assertEquals(-200.0, row.variance, 0.001)
        assertTrue(row.isAdverse)
        assertEquals(-20.0, row.variancePercent!!, 0.001)
    }

    // ─── No budget ────────────────────────────────────────────────────────

    @Test
    fun `no budget is not one hundred percent over`() {
        // Real spend against a zero budget is NOT "100% over" — it means
        // nobody set one. Reporting a percentage there invents a number a
        // board might act on.
        val statement = OperatingStatement.build(
            grid = listOf(cell(5010, "EXPENSE", period = 9, actual = 788.90, budget = 0.0)),
            upToPeriod = 9,
            span = StatementSpan.Month,
        )
        val row = statement.rows.single()

        assertFalse(row.hasBudget)
        assertNull(row.variancePercent)
        assertTrue(statement.hasNoBudget)
    }

    @Test
    fun `a fund with some budget is not flagged as unbudgeted`() {
        val statement = OperatingStatement.build(
            grid = listOf(
                cell(5010, "EXPENSE", period = 9, actual = 700.0, budget = 0.0),
                cell(5020, "EXPENSE", period = 9, actual = 900.0, budget = 1_000.0),
            ),
            upToPeriod = 9,
            span = StatementSpan.Month,
        )
        assertFalse(statement.hasNoBudget)
    }

    // ─── Span ─────────────────────────────────────────────────────────────

    @Test
    fun `year to date sums periods one through selected`() {
        // `actual` is the PERIOD's amount, not cumulative — YTD has to sum.
        val grid = listOf(
            cell(5010, "EXPENSE", period = 7, actual = 100.0, budget = 120.0),
            cell(5010, "EXPENSE", period = 8, actual = 200.0, budget = 120.0),
            cell(5010, "EXPENSE", period = 9, actual = 300.0, budget = 120.0),
            cell(5010, "EXPENSE", period = 10, actual = 999.0, budget = 120.0),
        )

        val month = OperatingStatement.build(grid, upToPeriod = 9, span = StatementSpan.Month)
        assertEquals(300.0, month.expenseActual, 0.001)
        assertEquals(120.0, month.expenseBudget, 0.001)

        // Periods 1..9 only — period 10 has not happened.
        val ytd = OperatingStatement.build(grid, upToPeriod = 9, span = StatementSpan.YearToDate)
        assertEquals(600.0, ytd.expenseActual, 0.001)
        assertEquals(360.0, ytd.expenseBudget, 0.001)
    }

    // ─── What is excluded ─────────────────────────────────────────────────

    @Test
    fun `balance sheet accounts are excluded`() {
        // An operating statement is a flow report. This filter is load-bearing
        // in live data where the budget sits entirely on balance-sheet
        // accounts: summing everything would show a healthy budget that has
        // nothing to do with operations.
        val statement = OperatingStatement.build(
            grid = listOf(
                cell(1000, "ASSET", period = 9, actual = 5_000.0, budget = 20_000.0, account = 1000),
                cell(2000, "LIABILITY", period = 9, actual = 1_000.0, budget = 35_000.0, account = 2000),
                cell(3000, "EQUITY", period = 9, actual = 2_000.0, budget = 26_000.0, account = 3000),
                cell(5010, "EXPENSE", period = 9, actual = 788.90, budget = 0.0),
            ),
            upToPeriod = 9,
            span = StatementSpan.Month,
        )

        assertEquals(listOf(5010), statement.rows.map { it.child })
        assertEquals(0.0, statement.expenseBudget, 0.001)
        assertTrue(statement.hasNoBudget)
    }

    @Test
    fun `empty accounts are dropped from the dense grid`() {
        // The server emits a dense 1..12 grid per leaf account, so most
        // accounts arrive as twelve empty rows.
        val grid = (1..12).map { cell(5999, "EXPENSE", period = it) } +
            cell(5010, "EXPENSE", period = 9, actual = 788.90)

        val statement = OperatingStatement.build(grid, upToPeriod = 9, span = StatementSpan.YearToDate)
        assertEquals(listOf(5010), statement.rows.map { it.child })
    }

    // ─── Ordering ─────────────────────────────────────────────────────────

    @Test
    fun `worst variance sorts first`() {
        // This report is read to find what went wrong.
        val statement = OperatingStatement.build(
            grid = listOf(
                cell(5010, "EXPENSE", period = 9, actual = 100.0, budget = 500.0),
                cell(5020, "EXPENSE", period = 9, actual = 900.0, budget = 500.0),
                cell(5030, "EXPENSE", period = 9, actual = 500.0, budget = 500.0),
            ),
            upToPeriod = 9,
            span = StatementSpan.Month,
        )
        assertEquals(listOf(5020, 5030, 5010), statement.rows.map { it.child })
    }

    @Test
    fun `a period's rows accumulate across the span rather than overwriting`() {
        val statement = OperatingStatement.build(
            grid = listOf(
                cell(5010, "EXPENSE", period = 1, actual = 10.0, budget = 5.0),
                cell(5010, "EXPENSE", period = 2, actual = 20.0, budget = 5.0),
            ),
            upToPeriod = 2,
            span = StatementSpan.YearToDate,
        )
        val row = statement.rows.single()
        assertEquals(30.0, row.actual, 0.001)
        assertEquals(10.0, row.budget, 0.001)
        assertTrue(abs(statement.netActual + 30.0) < 0.001)
    }
}
