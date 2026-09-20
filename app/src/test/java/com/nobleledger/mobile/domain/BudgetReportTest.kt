package com.nobleledger.mobile.domain

import com.nobleledger.mobile.data.model.Account
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The budget roll-up: the sign flip that makes revenue read positive, what
 * "year to date" covers, and what a year-end projection is made of.
 */
class BudgetReportTest {

    private fun account(
        child: Int,
        acctType: String,
        actual: List<Double> = List(12) { 0.0 },
        budget: List<Double> = List(12) { 0.0 },
        previous: List<Double> = List(12) { 0.0 },
        description: String = "Account $child",
    ) = Account(
        id = "id-$child",
        account = child / 1000 * 1000,
        child = child,
        acctType = acctType,
        description = description,
        period1 = actual[0], period2 = actual[1], period3 = actual[2], period4 = actual[3],
        period5 = actual[4], period6 = actual[5], period7 = actual[6], period8 = actual[7],
        period9 = actual[8], period10 = actual[9], period11 = actual[10], period12 = actual[11],
        budget1 = budget[0], budget2 = budget[1], budget3 = budget[2], budget4 = budget[3],
        budget5 = budget[4], budget6 = budget[5], budget7 = budget[6], budget8 = budget[7],
        budget9 = budget[8], budget10 = budget[9], budget11 = budget[10], budget12 = budget[11],
        previous1 = previous[0], previous2 = previous[1], previous3 = previous[2],
        previous4 = previous[3], previous5 = previous[4], previous6 = previous[5],
        previous7 = previous[6], previous8 = previous[7], previous9 = previous[8],
        previous10 = previous[9], previous11 = previous[10], previous12 = previous[11],
    )

    @Test
    fun `revenue is credit-stored and reads positive in the report`() {
        val report = BudgetReport.build(
            accounts = listOf(
                account(4000, "REVENUE", actual = List(12) { -100.0 }, budget = List(12) { -90.0 }),
                account(5000, "EXPENSE", actual = List(12) { 40.0 }, budget = List(12) { 50.0 }),
            ),
            year = 2026,
            monthsElapsed = 12,
        )

        assertEquals(1_200.0, report.totalRevenueYTD, 0.001)
        assertEquals(1_080.0, report.totalRevenueBudgetYTD, 0.001)
        assertEquals(480.0, report.totalExpenseYTD, 0.001)
        assertEquals(720.0, report.netCashFlowYTD, 0.001)
    }

    @Test
    fun `year to date covers only the elapsed months`() {
        val report = BudgetReport.build(
            accounts = listOf(account(5000, "EXPENSE", actual = List(12) { 10.0 })),
            year = 2026,
            monthsElapsed = 3,
        )
        assertEquals(30.0, report.totalExpenseYTD, 0.001)
        assertEquals("Mar", report.throughMonthLabel)
    }

    @Test
    fun `the year-end projection is elapsed actuals plus remaining budget`() {
        val report = BudgetReport.build(
            accounts = listOf(
                account(
                    5000,
                    "EXPENSE",
                    actual = List(12) { 10.0 },
                    budget = List(12) { 100.0 },
                )
            ),
            year = 2026,
            monthsElapsed = 4,
        )
        // Four months of 10 actual, eight of 100 budget.
        assertEquals(840.0, report.projectedExpense, 0.001)
        assertEquals(1_200.0, report.fullYearExpenseBudget, 0.001)
    }

    @Test
    fun `favourable means above plan for revenue and below plan for expense`() {
        val report = BudgetReport.build(
            accounts = listOf(
                account(4000, "REVENUE", actual = List(12) { -10.0 }, budget = List(12) { -5.0 }),
                account(5000, "EXPENSE", actual = List(12) { 10.0 }, budget = List(12) { 5.0 }),
            ),
            year = 2026,
            monthsElapsed = 12,
        )

        // Revenue over plan is good; the same overshoot on an expense is not.
        assertTrue(report.revenueLines.single().ytdFavorable)
        assertFalse(report.expenseLines.single().ytdFavorable)
    }

    @Test
    fun `balance sheet accounts are left out of the roll-up`() {
        val report = BudgetReport.build(
            accounts = listOf(
                account(1000, "ASSET", actual = List(12) { 500.0 }, budget = List(12) { 500.0 }),
                account(5000, "EXPENSE", actual = List(12) { 10.0 }),
            ),
            year = 2026,
            monthsElapsed = 12,
        )
        assertTrue(report.revenueLines.isEmpty())
        assertEquals(listOf(5000), report.expenseLines.map { it.child })
        assertEquals(120.0, report.totalExpenseYTD, 0.001)
    }

    @Test
    fun `months elapsed is clamped into the year`() {
        val accounts = listOf(account(5000, "EXPENSE", actual = List(12) { 10.0 }))
        assertEquals(10.0, BudgetReport.build(accounts, 2026, 0).totalExpenseYTD, 0.001)
        assertEquals(120.0, BudgetReport.build(accounts, 2026, 99).totalExpenseYTD, 0.001)
    }

    @Test
    fun `a flipped zero does not become negative zero`() {
        // -1 * 0.0 is IEEE -0.0, which renders as "-$0.00".
        val report = BudgetReport.build(
            accounts = listOf(account(4000, "REVENUE")),
            year = 2026,
            monthsElapsed = 12,
        )
        val month = report.revenueLines.single().monthly.first()
        assertFalse(1.0 / month.actual < 0)
        assertEquals(0.0, month.actual, 0.0)
    }

    @Test
    fun `the expense distribution collapses everything past the top slices`() {
        val accounts = (1..10).map {
            account(5000 + it, "EXPENSE", actual = List(12) { _ -> it.toDouble() }, description = "Cat $it")
        }
        val categories = BudgetReport.build(accounts, 2026, 12).expenseCategories

        // Eight named slices plus one "Other".
        assertEquals(9, categories.size)
        assertEquals("Other", categories.last().name)
        // The tail is the two smallest, not dropped.
        assertEquals((1 + 2) * 12.0, categories.last().actual, 0.001)
    }

    @Test
    fun `categories with no actual are not charted`() {
        val report = BudgetReport.build(
            accounts = listOf(account(5000, "EXPENSE", budget = List(12) { 100.0 })),
            year = 2026,
            monthsElapsed = 12,
        )
        assertTrue(report.expenseCategories.isEmpty())
    }
}
