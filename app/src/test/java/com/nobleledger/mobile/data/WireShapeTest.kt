package com.nobleledger.mobile.data

import com.nobleledger.mobile.data.model.AgingBill
import com.nobleledger.mobile.data.model.BankAccount
import com.nobleledger.mobile.data.model.CashMovement
import com.nobleledger.mobile.data.model.FundTarget
import com.nobleledger.mobile.data.model.JournalDetail
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The wire shapes that have bitten this app before: `pgtype.Numeric` arriving
 * as a string, nullable columns the OpenAPI schema calls required, and the
 * fields whose absence must NOT decode as a number.
 */
class WireShapeTest {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
        encodeDefaults = false
    }

    // ─── Flexible numerics ────────────────────────────────────────────────

    @Test
    fun `a numeric arriving as a string decodes`() {
        // pgx renders numerics unquoted today, but the project convention is
        // that every numeric on this API may arrive as a string.
        val detail = json.decodeFromString<JournalDetail>(
            """{"journal_id":1,"journal_subid":2,"debit":"1250.75","credit":0}"""
        )
        assertEquals(1_250.75, detail.debit!!, 0.001)
        assertEquals(0.0, detail.credit!!, 0.001)
    }

    @Test
    fun `an absent numeric is null rather than zero`() {
        val detail = json.decodeFromString<JournalDetail>("""{"journal_id":1,"journal_subid":2}""")
        assertNull(detail.debit)
        assertNull(detail.credit)
    }

    @Test
    fun `a null numeric is null rather than zero`() {
        val detail = json.decodeFromString<JournalDetail>(
            """{"journal_id":1,"journal_subid":2,"debit":null}"""
        )
        assertNull(detail.debit)
    }

    // ─── Fund targets ─────────────────────────────────────────────────────

    @Test
    fun `fund target decodes the pgtype shape including nulls`() {
        val rows = json.decodeFromString<List<FundTarget>>(
            """
            [
              {"id":"01a06b6c","target_balance":50000.00,"notes":null,
               "updated_at":"2026-09-04T07:58:15.846894Z","updated_by":"@mstoews",
               "fund":"OPER","as_of_date":"2025-12-31"},
              {"id":"01a06b6d","target_balance":125000.00,"notes":"per 2025 reserve study",
               "updated_by":null,"fund":"RES","as_of_date":null}
            ]
            """.trimIndent()
        )

        assertEquals(2, rows.size)
        assertEquals("OPER", rows[0].fund)
        assertEquals(50_000.0, rows[0].targetBalance, 0.001)
        assertNull(rows[0].notes)
        assertEquals("2025-12-31", rows[0].asOfDate)
        assertEquals("@mstoews", rows[0].updatedBy)

        assertEquals(125_000.0, rows[1].targetBalance, 0.001)
        assertEquals("per 2025 reserve study", rows[1].notes)
        assertNull(rows[1].asOfDate)
        assertNull(rows[1].updatedBy)
    }

    @Test
    fun `fund target accepts a numeric as a string`() {
        val rows = json.decodeFromString<List<FundTarget>>(
            """[{"id":"x","target_balance":"125000.00","fund":"RES"}]"""
        )
        assertEquals(125_000.0, rows[0].targetBalance, 0.001)
    }

    @Test(expected = SerializationException::class)
    fun `a missing target balance fails rather than decoding as zero`() {
        // A target of zero and no target are different values with different
        // meanings. Defaulting a decode miss would report the fund's whole
        // balance as a surplus.
        json.decodeFromString<List<FundTarget>>("""[{"id":"x","target_balance":null,"fund":"RES"}]""")
    }

    // ─── Bank accounts ────────────────────────────────────────────────────

    @Test
    fun `an unmapped bank account decodes with a null gl child`() {
        // The OpenAPI schema lists gl_child as required, but the row is
        // nullable: a freshly linked account has no mapping, and decoding it
        // as non-optional blanked the whole tab.
        val account = json.decodeFromString<BankAccount>(
            """{"id":"a1","name":"Chequing","active":true,"balance_current":"1042.11"}"""
        )
        assertNull(account.glChild)
        assertFalse(account.isMapped)
        assertEquals(1_042.11, account.balanceCurrent!!, 0.001)
    }

    // ─── Cash movements ───────────────────────────────────────────────────

    @Test
    fun `cash movement signs follow the server convention not plaid's`() {
        // Positive is an inflow here, the opposite of Plaid.
        val inflow = json.decodeFromString<CashMovement>(
            """{"id":"m1","bank_account_id":"a1","amount":250.00,"currency":"USD",
                "date":"2026-09-01","status":"posted","journal_id":7}"""
        )
        assertTrue(inflow.isMoneyIn)
        assertFalse(inflow.isOutstanding)

        val outflow = json.decodeFromString<CashMovement>(
            """{"id":"m2","bank_account_id":"a1","amount":-250.00,"currency":"USD",
                "date":"2026-09-01","status":"posted"}"""
        )
        assertFalse(outflow.isMoneyIn)
        // journal_id IS NULL is the reconciliation-status source of truth.
        assertTrue(outflow.isOutstanding)
        assertEquals("Withdrawal", outflow.displayName)
    }

    // ─── Aging bills ──────────────────────────────────────────────────────

    @Test
    fun `an aging bill decodes without the retired booked flag`() {
        // `booked` is no longer sent; decoding it as a non-optional Bool made
        // every aging-bills read fail.
        val bill = json.decodeFromString<AgingBill>(
            """{"journal_id":42,"vendor_id":"v1","invoice_number":"INV-9","description":"Roof",
                "transaction_date":"2026-08-01","due_date":"2026-09-01","amount":"1000.00",
                "amount_paid":"250.00","remainder":"750.00","status":"OPEN","funds":[],
                "journal_status":"CLOSED","approval_status":"PENDING"}"""
        )

        assertEquals(42, bill.journalId)
        assertEquals(750.0, bill.remainderValue, 0.001)
        // Settlement state and GL lifecycle are separate questions.
        assertFalse(bill.isPaid)
        assertTrue(bill.isPosted)
        assertFalse(bill.isDraft)
        assertTrue(bill.awaitsSignOff)
    }
}
