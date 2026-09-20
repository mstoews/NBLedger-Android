package com.nobleledger.mobile.domain

import com.nobleledger.mobile.data.model.ComparisonTrialBalanceRow
import com.nobleledger.mobile.data.model.FundRef
import com.nobleledger.mobile.data.model.FundTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * The accounting in the fund position report: what makes up a position, what a
 * missing target must not become, and the continuity that lets a reader check
 * the closing figure without trusting it.
 */
class FundPositionTest {

    private fun fund(code: String, name: String) =
        FundRef(id = "id-$code", fund = code, description = name, restriction = "unrestricted")

    private fun target(fund: String, balance: Double, asOf: String? = null) =
        FundTarget(id = "t-$fund", fund = fund, targetBalance = balance, asOfDate = asOf)

    /**
     * A twelve-period grid generated from per-period activity, the way the
     * server's window function does it: closing = opening + running actual.
     * Keeps the fixtures honest instead of hand-writing closings.
     */
    private fun grid(
        opening: Map<Int, Double> = emptyMap(),
        activity: List<Triple<Int, Int, Double>> = emptyList(), // child, period, amount
        accounts: Map<Int, String>,
    ): List<ComparisonTrialBalanceRow> = accounts.flatMap { (child, type) ->
        var running = opening[child] ?: 0.0
        (1..12).map { period ->
            val actual = activity.filter { it.first == child && it.second == period }
                .sumOf { it.third }
            running += actual
            ComparisonTrialBalanceRow(
                account = child,
                child = child,
                description = "Account",
                acctType = type,
                period = period,
                opening = opening[child] ?: 0.0,
                actual = actual,
                budget = 0.0,
                closing = running,
            )
        }
    }

    // ─── What a position is made of ───────────────────────────────────────

    @Test
    fun `position is assets plus liabilities not the equity account`() {
        // The live books post transfers to the 3000 fund-balance accounts
        // mid-year, so equity is NOT an opening balance. Position has to come
        // off the balance sheet: assets arrive positive, liabilities negative.
        val g = grid(
            activity = listOf(
                Triple(1000, 3, 118_761.50),
                Triple(2000, 3, -26_387.90),
                Triple(3000, 7, -110_000.0),
                Triple(5000, 3, 110_000.0),
            ),
            accounts = mapOf(
                1000 to "ASSET", 2000 to "LIABILITY", 3000 to "EQUITY", 5000 to "EXPENSE",
            ),
        )
        val report = FundPositionReport.build(
            grids = mapOf("OPER" to g),
            funds = listOf(fund("OPER", "Operating fund")),
            targets = emptyList(),
            upToPeriod = 9,
        )

        // 118,761.50 - 26,387.90, and nothing from equity or expense.
        assertEquals(92_373.60, report.positions[0].closing, 0.001)
    }

    @Test
    fun `revenue and expense are excluded from position`() {
        val g = grid(
            activity = listOf(
                Triple(1000, 1, 1_000.0),
                Triple(4000, 1, -5_000.0),
                Triple(5000, 1, 5_000.0),
            ),
            accounts = mapOf(1000 to "ASSET", 4000 to "REVENUE", 5000 to "EXPENSE"),
        )
        val report = FundPositionReport.build(
            grids = mapOf("RES" to g),
            funds = listOf(fund("RES", "Reserve")),
            targets = emptyList(),
            upToPeriod = 6,
        )

        // Flows moved the position; they are not part of it.
        assertEquals(1_000.0, report.positions[0].closing, 0.001)
    }

    @Test
    fun `opening is not multiplied by the twelve periods it repeats on`() {
        // The server carries OPENING onto every one of the twelve period rows.
        // Summing the grid naively gives twelve times the opening balance.
        val g = grid(
            opening = mapOf(1000 to 50_000.0),
            activity = listOf(Triple(1000, 4, 5_000.0)),
            accounts = mapOf(1000 to "ASSET"),
        )
        val position = FundPositionReport.build(
            grids = mapOf("OPER" to g),
            funds = listOf(fund("OPER", "Operating")),
            targets = emptyList(),
            upToPeriod = 9,
        ).positions[0]

        assertEquals(50_000.0, position.opening, 0.001)
        assertEquals(55_000.0, position.closing, 0.001)
        assertEquals(5_000.0, position.movement, 0.001)
    }

    @Test
    fun `closing is as at the selected period not the whole year`() {
        val g = grid(
            activity = listOf(Triple(1000, 3, 10_000.0), Triple(1000, 11, 90_000.0)),
            accounts = mapOf(1000 to "ASSET"),
        )
        val funds = listOf(fund("OPER", "Operating"))

        val atPeriod9 = FundPositionReport.build(mapOf("OPER" to g), funds, emptyList(), 9)
        val atPeriod12 = FundPositionReport.build(mapOf("OPER" to g), funds, emptyList(), 12)

        assertEquals(10_000.0, atPeriod9.positions[0].closing, 0.001)
        assertEquals(100_000.0, atPeriod12.positions[0].closing, 0.001)
    }

    // ─── The missing target ───────────────────────────────────────────────

    @Test
    fun `a fund with no target has no gap rather than a gap of its whole balance`() {
        val g = grid(activity = listOf(Triple(1000, 1, 140_062.90)), accounts = mapOf(1000 to "ASSET"))
        val position = FundPositionReport.build(
            grids = mapOf("CAP" to g),
            funds = listOf(fund("CAP", "Capital Reserve")),
            targets = emptyList(),
            upToPeriod = 9,
        ).positions[0]

        assertNull(position.target)
        assertNull(position.gap)
        assertNull(position.fundedPercent)
        assertFalse(position.hasTarget)
        // The balance is still reported; only the comparison is withheld.
        assertEquals(140_062.90, position.closing, 0.001)
    }

    @Test
    fun `totals cover targeted funds only so a shortfall cannot become a surplus`() {
        // OPER holds 40,000 against a 50,000 target — 10,000 short. SPE holds
        // 60,000 with no target. Totalling all closings against the one target
        // would report a 50,000 surplus on a fund that is under water.
        val oper = grid(activity = listOf(Triple(1000, 1, 40_000.0)), accounts = mapOf(1000 to "ASSET"))
        val spe = grid(activity = listOf(Triple(1000, 1, 60_000.0)), accounts = mapOf(1000 to "ASSET"))

        val report = FundPositionReport.build(
            grids = mapOf("OPER" to oper, "SPE" to spe),
            funds = listOf(fund("OPER", "Operating"), fund("SPE", "Special Levy")),
            targets = listOf(target("OPER", 50_000.0)),
            upToPeriod = 9,
        )

        assertEquals(100_000.0, report.totalClosing, 0.001)
        assertEquals(50_000.0, report.totalTarget!!, 0.001)
        assertEquals(40_000.0, report.totalTargetedClosing, 0.001)
        assertEquals(-10_000.0, report.totalGap!!, 0.001)
        assertTrue(report.hasUntargetedFunds)
        assertEquals(listOf("OPER"), report.targeted.map { it.fund })
        assertEquals(listOf("SPE"), report.untargeted.map { it.fund })
    }

    @Test
    fun `no targets anywhere leaves the total gap unstated not zero`() {
        val g = grid(activity = listOf(Triple(1000, 1, 5_000.0)), accounts = mapOf(1000 to "ASSET"))
        val report = FundPositionReport.build(
            grids = mapOf("CAP" to g),
            funds = listOf(fund("CAP", "Capital")),
            targets = emptyList(),
            upToPeriod = 9,
        )

        // A zero gap would read as "exactly on target".
        assertNull(report.totalTarget)
        assertNull(report.totalGap)
        assertEquals(5_000.0, report.totalClosing, 0.001)
    }

    @Test
    fun `a target of zero is not a missing target`() {
        val g = grid(activity = listOf(Triple(1000, 1, 1_000.0)), accounts = mapOf(1000 to "ASSET"))
        val position = FundPositionReport.build(
            grids = mapOf("SPE" to g),
            funds = listOf(fund("SPE", "Special Levy")),
            targets = listOf(target("SPE", 0.0)),
            upToPeriod = 9,
        ).positions[0]

        assertTrue(position.hasTarget)
        assertEquals(1_000.0, position.gap!!, 0.001)
        // Funded percent against a zero target is not a number to show.
        assertNull(position.fundedPercent)
    }

    @Test
    fun `targets match their fund regardless of case`() {
        val g = grid(activity = listOf(Triple(1000, 1, 10_000.0)), accounts = mapOf(1000 to "ASSET"))
        val report = FundPositionReport.build(
            grids = mapOf("oper" to g),
            funds = listOf(fund("oper", "Operating")),
            targets = listOf(target("OPER", 8_000.0)),
            upToPeriod = 9,
        )
        assertEquals(2_000.0, report.positions[0].gap!!, 0.001)
    }

    @Test
    fun `two targets for one fund use the most recently reviewed`() {
        val g = grid(activity = listOf(Triple(1000, 1, 10_000.0)), accounts = mapOf(1000 to "ASSET"))
        val report = FundPositionReport.build(
            grids = mapOf("RES" to g),
            funds = listOf(fund("RES", "Reserve")),
            targets = listOf(
                target("RES", 5_000.0, asOf = "2024-12-31"),
                target("RES", 9_000.0, asOf = "2025-12-31"),
            ),
            upToPeriod = 9,
        )
        assertEquals(9_000.0, report.positions[0].target!!, 0.001)
    }

    // ─── Gap direction ────────────────────────────────────────────────────

    @Test
    fun `a shortfall is negative and a surplus positive`() {
        val short = grid(activity = listOf(Triple(1000, 1, 90_000.0)), accounts = mapOf(1000 to "ASSET"))
        val over = grid(activity = listOf(Triple(1000, 1, 140_062.90)), accounts = mapOf(1000 to "ASSET"))

        val report = FundPositionReport.build(
            grids = mapOf("RES" to short, "OPER" to over),
            funds = listOf(fund("RES", "Reserve"), fund("OPER", "Operating")),
            targets = listOf(target("RES", 125_000.0), target("OPER", 50_000.0)),
            upToPeriod = 9,
        )

        val res = report.positions.single { it.fund == "RES" }
        assertEquals(-35_000.0, res.gap!!, 0.001)
        assertTrue(res.isShort)
        assertEquals(72.0, res.fundedPercent!!, 0.001)

        val oper = report.positions.single { it.fund == "OPER" }
        assertEquals(90_062.90, oper.gap!!, 0.001)
        assertFalse(oper.isShort)
    }

    // ─── Funds that exist but hold nothing ────────────────────────────────

    @Test
    fun `a fund with no balances still appears`() {
        // Dropping it would make the fund list on this report disagree with
        // the one on every other screen.
        val report = FundPositionReport.build(
            grids = emptyMap(),
            funds = listOf(fund("SPE", "Special Levy Fund")),
            targets = emptyList(),
            upToPeriod = 9,
        )

        assertEquals(1, report.positions.size)
        assertEquals(0.0, report.positions[0].closing, 0.001)
        assertFalse(report.positions[0].hasTarget)
    }

    // ─── Continuity against the other side of the books ───────────────────

    @Test
    fun `movement reconciles with what was booked to flows and equity`() {
        // The check the screen runs: change in net assets == -(equity +
        // revenue + expense).
        val g = grid(
            activity = listOf(
                Triple(1000, 5, 118_761.50),
                Triple(2000, 5, -26_387.90),
                Triple(3000, 1, 2_000.0),
                Triple(3000, 7, -110_000.0),
                Triple(3010, 5, -256_000.0),
                Triple(4000, 7, -11_541.50),
                Triple(5000, 5, 283_167.90),
            ),
            accounts = mapOf(
                1000 to "ASSET", 2000 to "LIABILITY", 3000 to "EQUITY",
                3010 to "EQUITY", 4000 to "REVENUE", 5000 to "EXPENSE",
            ),
        )
        val report = FundPositionReport.build(
            grids = mapOf("OPER" to g),
            funds = listOf(fund("OPER", "Operating")),
            targets = emptyList(),
            upToPeriod = 9,
        )

        val fromFlows = FundPositionReport.movementFromFlows(g, upToPeriod = 9)
        assertTrue(abs(report.positions[0].movement - fromFlows) < 0.01)
        assertTrue(abs(report.positions[0].movement - 92_373.60) < 0.01)
    }

    @Test
    fun `unbalanced books make the two sides disagree`() {
        // An asset with no offsetting credit anywhere: the balance-sheet
        // movement is 1,000 and the flow side says nothing moved.
        val g = grid(activity = listOf(Triple(1000, 2, 1_000.0)), accounts = mapOf(1000 to "ASSET"))
        val report = FundPositionReport.build(
            grids = mapOf("OPER" to g),
            funds = listOf(fund("OPER", "Operating")),
            targets = emptyList(),
            upToPeriod = 9,
        )

        assertEquals(1_000.0, report.positions[0].movement, 0.001)
        assertEquals(0.0, FundPositionReport.movementFromFlows(g, upToPeriod = 9), 0.001)
    }

    @Test
    fun `a fund dropped from the report is not totalled as zero`() {
        // The screen omits funds whose grid failed to load and names them
        // separately. Anything carried at zero here would understate the
        // corporation by whatever that fund holds.
        val g = grid(activity = listOf(Triple(1000, 1, 40_000.0)), accounts = mapOf(1000 to "ASSET"))
        val report = FundPositionReport.build(
            grids = mapOf("OPER" to g),
            funds = listOf(fund("OPER", "Operating")), // RES deliberately absent
            targets = listOf(target("OPER", 50_000.0)),
            upToPeriod = 9,
        )

        assertEquals(1, report.positions.size)
        assertEquals(40_000.0, report.totalClosing, 0.001)
        assertFalse(report.hasUntargetedFunds)
    }
}
