package com.nobleledger.mobile.domain

import com.nobleledger.mobile.data.model.ComparisonTrialBalanceRow
import com.nobleledger.mobile.data.model.FundRef
import com.nobleledger.mobile.data.model.FundTarget

/**
 * One fund's position for a year, with the board target if one exists.
 *
 * Position is net assets, not a fund-balance account.
 * `comparison_trial_balance_by_fund` already carries `opening` and a running
 * `closing` per leaf account, so summing the asset and liability rows for one
 * period gives the fund's position at that period directly. That is
 * deliberately NOT read off the equity accounts: in live data those carry
 * mid-year transfers, so treating them as an opening balance would be wrong by
 * the value of every transfer.
 *
 * Amounts are in book sign, where liabilities are already negative, so
 * `assets + liabilities` is the position with no sign gymnastics.
 */
data class FundPosition(
    val fund: String,
    val name: String,
    /**
     * Position carried in from the prior year. Zero when the tenant has no
     * prior year loaded, which is not the same as a fund that opened at zero
     * but is indistinguishable from the data.
     */
    val opening: Double,
    /** Position at the selected period: opening plus everything booked since. */
    val closing: Double,
    /**
     * Null when no board target exists for this fund. Distinct from a target
     * of zero: absence means nobody set one, and reporting the whole balance
     * as the gap would be an invented number.
     */
    val target: Double?,
    /** When the target was last set or reviewed. */
    val targetAsOf: String?,
) {
    val movement: Double get() = closing - opening

    /** Positive is a surplus over target, negative a shortfall. */
    val gap: Double? get() = target?.let { closing - it }

    /**
     * Share of target held. Null with no target, and null at a target of zero —
     * "infinitely funded" is not a thing to put in front of a board.
     */
    val fundedPercent: Double?
        get() = target?.takeIf { it != 0.0 }?.let { closing / it * 100 }

    val hasTarget: Boolean get() = target != null
    val isShort: Boolean get() = (gap ?: 0.0) < 0
}

/** Every fund's position for one period, plus the totals a board reads first. */
data class FundPositionReport(val positions: List<FundPosition>) {

    /**
     * Total position across every fund, targeted or not. This is the whole
     * corporation's net assets and is always meaningful.
     */
    val totalClosing: Double get() = positions.sumOf { it.closing }

    val targeted: List<FundPosition> get() = positions.filter { it.hasTarget }
    val untargeted: List<FundPosition> get() = positions.filter { !it.hasTarget }

    /**
     * Totals over the targeted funds only. Summing a target across funds that
     * have none would understate the target and turn a shortfall into a
     * surplus — the same error as treating a missing target as zero, one level
     * up.
     */
    val totalTarget: Double?
        get() = targeted.takeIf { it.isNotEmpty() }?.sumOf { it.target ?: 0.0 }

    val totalTargetedClosing: Double get() = targeted.sumOf { it.closing }

    val totalGap: Double? get() = totalTarget?.let { totalTargetedClosing - it }

    /**
     * True when some funds sit outside the totalled target, so the header can
     * say the total is partial rather than quietly implying it is complete.
     */
    val hasUntargetedFunds: Boolean get() = untargeted.isNotEmpty()

    companion object {
        /**
         * Builds the report from one trial-balance grid per fund.
         *
         * @param grids fund code to that fund's comparison trial balance.
         * @param funds `funds_list`, which defines both the set of funds and
         *   their display names.
         * @param targets `fund_targets_list`. Absent means no target.
         * @param upToPeriod the period whose closing position to report.
         */
        fun build(
            grids: Map<String, List<ComparisonTrialBalanceRow>>,
            funds: List<FundRef>,
            targets: List<FundTarget>,
            upToPeriod: Int,
        ): FundPositionReport {
            // Two targets for one fund should not happen; if it does, the most
            // recently reviewed one is the one the board is working from.
            val targetsByFund = targets
                .groupBy { it.fund.uppercase() }
                .mapValues { (_, group) -> group.maxByOrNull { it.asOfDate.orEmpty() }!! }

            val positions = funds.map { fund ->
                val grid = grids[fund.fund].orEmpty()
                val target = targetsByFund[fund.fund.uppercase()]
                FundPosition(
                    fund = fund.fund,
                    name = fund.description ?: fund.fund,
                    opening = openingPosition(grid),
                    closing = closingPosition(grid, upToPeriod),
                    target = target?.targetBalance,
                    targetAsOf = target?.asOfDate,
                )
            }
            return FundPositionReport(positions)
        }

        /**
         * Only the balance sheet makes up a position. Revenue and expense are
         * the flows that moved it and are already folded into `closing`;
         * adding them would count the same money twice.
         */
        private fun isPositionAccount(acctType: String): Boolean {
            val t = acctType.uppercase()
            return t == "ASSET" || t == "LIABILITY"
        }

        /**
         * `opening` is carried onto all twelve period rows of each account, so
         * it is summed over a single period to avoid multiplying it by twelve.
         */
        private fun openingPosition(grid: List<ComparisonTrialBalanceRow>): Double =
            grid.filter { it.period == 1 && isPositionAccount(it.acctType) }
                .sumOf { it.openingValue }

        private fun closingPosition(grid: List<ComparisonTrialBalanceRow>, period: Int): Double =
            grid.filter { it.period == period && isPositionAccount(it.acctType) }
                .sumOf { it.closingValue }

        /**
         * Independent check on `movement`, from the other side of the books:
         * the change in net assets equals the negated sum of everything booked
         * to equity, revenue and expense. Assets and liabilities never appear,
         * so a mismatch means the fund's journals do not balance within the
         * fund — which the view warns about rather than presenting a figure it
         * cannot stand behind.
         */
        fun movementFromFlows(grid: List<ComparisonTrialBalanceRow>, upToPeriod: Int): Double =
            -grid.filter { it.period <= upToPeriod && !isPositionAccount(it.acctType) }
                .sumOf { it.actualValue }
    }
}
