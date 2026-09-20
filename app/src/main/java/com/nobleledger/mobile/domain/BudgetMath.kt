package com.nobleledger.mobile.domain

import com.nobleledger.mobile.data.model.BudgetAccount
import kotlin.math.abs
import kotlin.math.roundToLong

/** How an annual figure is distributed across the twelve months. */
enum class SpreadMode(val label: String) {
    Seasonal("Seasonal"),
    Even("Even"),
}

/**
 * Mutable editor row in DISPLAY space (revenue flipped positive). Tracks its
 * original values so the editor can tell what is dirty.
 */
data class EditableBudgetRow(
    val child: Int,
    val account: Int,
    val acctType: String,
    val description: String,
    val isRevenue: Boolean,
    val months: List<Double>,
    val original: List<Double>,
) {
    val annual: Double get() = months.sum()

    val isDirty: Boolean get() = months.indices.any { abs(months[it] - original[it]) > 0.005 }

    /** -1 for revenue (credit-natured), 1 otherwise. */
    private val sign: Double get() = if (isRevenue) -1.0 else 1.0

    /** Raw (credit-natured) months for the save payload. */
    val rawMonths: List<Double> get() = months.map { BudgetReport.flip(it, sign) }

    companion object {
        fun from(account: BudgetAccount): EditableBudgetRow {
            val sign = if (account.isRevenue) -1.0 else 1.0
            val display = account.monthly.map { BudgetReport.flip(it, sign) }
            return EditableBudgetRow(
                child = account.child,
                account = account.account,
                acctType = account.acctType,
                description = account.displayDescription,
                isRevenue = account.isRevenue,
                months = display,
                original = display,
            )
        }
    }
}

/** Ported from noble-web's budget-generator.ts. */
object BudgetMath {

    /** Monthly seasonality weights. */
    val SEASONAL_CURVE = listOf(
        0.95, 0.88, 1.02, 1.05, 1.10, 0.98,
        0.85, 0.90, 1.05, 1.12, 1.08, 1.02,
    )

    /**
     * Blends grown prior-year actuals with the existing budget. All lists are
     * 12 long and in the same sign space; weight 1 is pure grown actuals,
     * weight 0 is the existing budget untouched.
     */
    fun generate(
        priorActual: List<Double>,
        existingBudget: List<Double>,
        growthPct: Double,
        weight: Double,
    ): List<Double> {
        val growth = 1 + growthPct / 100
        return List(12) { i ->
            val prev = priorActual.getOrElse(i) { 0.0 } * growth
            val existing = existingBudget.getOrElse(i) { 0.0 }
            round2(prev * weight + existing * (1 - weight))
        }
    }

    /**
     * Distributes an annual figure across twelve months by the chosen curve.
     * December absorbs the rounding remainder so the months sum to [annual]
     * exactly.
     */
    fun spread(annual: Double, mode: SpreadMode): List<Double> {
        val weights = if (mode == SpreadMode.Even) List(12) { 1.0 } else SEASONAL_CURVE
        val total = weights.sum()
        if (total == 0.0) return List(12) { 0.0 }

        val head = (0 until 11).map { round2(annual * weights[it] / total) }
        return head + round2(annual - head.sum())
    }

    private fun round2(value: Double): Double = (value * 100).roundToLong() / 100.0
}
