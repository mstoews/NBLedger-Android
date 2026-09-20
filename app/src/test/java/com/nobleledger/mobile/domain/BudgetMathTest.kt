package com.nobleledger.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * The budget generator/spread math, mirroring noble-web's
 * budget-generator.spec.ts so the ported logic stays behaviour-compatible.
 */
class BudgetMathTest {

    // ─── generate ─────────────────────────────────────────────────────────

    @Test
    fun `weight one and growth zero reproduces prior actuals`() {
        val prior = (1..12).map { it * 100.0 }
        val out = BudgetMath.generate(
            priorActual = prior,
            existingBudget = List(12) { 999.0 },
            growthPct = 0.0,
            weight = 1.0,
        )
        // weight = 1 ignores the existing budget; growth = 0 is identity.
        assertEquals(prior, out)
    }

    @Test
    fun `growth is applied to prior actuals`() {
        val out = BudgetMath.generate(
            priorActual = List(12) { 100.0 },
            existingBudget = List(12) { 0.0 },
            growthPct = 10.0,
            weight = 1.0,
        )
        assertTrue(out.all { abs(it - 110.0) < 0.001 })
    }

    @Test
    fun `weight zero keeps the existing budget`() {
        val existing = (1..12).map { it * 50.0 }
        val out = BudgetMath.generate(
            priorActual = List(12) { 9_999.0 },
            existingBudget = existing,
            growthPct = 25.0,
            weight = 0.0,
        )
        // weight = 0 ignores prior actuals entirely.
        assertEquals(existing, out)
    }

    @Test
    fun `a half blend averages the two sources`() {
        val out = BudgetMath.generate(
            priorActual = List(12) { 200.0 },
            existingBudget = List(12) { 100.0 },
            growthPct = 0.0,
            weight = 0.5,
        )
        assertTrue(out.all { abs(it - 150.0) < 0.001 })
    }

    @Test
    fun `a short prior-year list is padded with zeros rather than throwing`() {
        val out = BudgetMath.generate(
            priorActual = listOf(100.0),
            existingBudget = List(12) { 0.0 },
            growthPct = 0.0,
            weight = 1.0,
        )
        assertEquals(12, out.size)
        assertEquals(100.0, out[0], 0.001)
        assertEquals(0.0, out[11], 0.001)
    }

    // ─── spread ───────────────────────────────────────────────────────────

    @Test
    fun `an even spread distributes equally`() {
        val out = BudgetMath.spread(1_200.0, SpreadMode.Even)
        assertTrue(out.all { abs(it - 100.0) < 0.001 })
        assertEquals(1_200.0, out.sum(), 0.001)
    }

    @Test
    fun `a seasonal spread matches the curve and sums exactly`() {
        val out = BudgetMath.spread(1_200.0, SpreadMode.Seasonal)
        // The curve sums to 12, so month i = annual * curve[i] / 12.
        assertEquals(95.0, out[0], 0.001)
        assertEquals(85.0, out[6], 0.001)
        assertEquals(1_200.0, out.sum(), 0.001)
    }

    @Test
    fun `december absorbs the rounding remainder`() {
        // 1000 / 12 does not divide evenly.
        val out = BudgetMath.spread(1_000.0, SpreadMode.Even)
        assertEquals(1_000.0, out.sum(), 0.001)
    }

    @Test
    fun `spreading zero gives twelve zeros`() {
        assertTrue(BudgetMath.spread(0.0, SpreadMode.Seasonal).all { it == 0.0 })
        assertTrue(BudgetMath.spread(0.0, SpreadMode.Even).all { it == 0.0 })
    }

    @Test
    fun `a negative annual spreads negatively and still sums exactly`() {
        val out = BudgetMath.spread(-1_200.0, SpreadMode.Even)
        assertTrue(out.all { it < 0 })
        assertEquals(-1_200.0, out.sum(), 0.001)
    }
}
