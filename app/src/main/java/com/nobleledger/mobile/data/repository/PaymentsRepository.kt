package com.nobleledger.mobile.data.repository

import com.nobleledger.mobile.data.model.APPayment
import com.nobleledger.mobile.data.model.PaymentApplyLine
import com.nobleledger.mobile.data.model.PaymentTxnLine
import com.nobleledger.mobile.data.model.PostPaymentRequest
import com.nobleledger.mobile.data.model.PostPaymentResponse
import com.nobleledger.mobile.data.model.ReadPaymentsByDateRequest
import com.nobleledger.mobile.data.remote.NobleLedgerApi
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Confirming AP payments the web raised.
 *
 * `post_payment` is the only route that flips `approval_state` to APPROVED —
 * `SetPaymentApprovalState` exists in SQL but is exposed on no route — so
 * confirming and posting are the same act.
 */
@Singleton
class PaymentsRepository @Inject constructor(
    private val api: NobleLedgerApi,
) {
    suspend fun awaitingConfirmation(from: LocalDate, to: LocalDate): List<APPayment> =
        api.fetchPaymentsByDate(ReadPaymentsByDateRequest(from.toString(), to.toString()))
            .filter { it.awaitsConfirmation }
            .sortedByDescending { it.receiptDate.orEmpty() }

    /** The GL lines the web built for this payment. */
    suspend fun txnLines(paymentId: Int): List<PaymentTxnLine> = api.fetchPaymentTxnLines(paymentId)

    /** Which charges this payment settles. */
    suspend fun applyLines(paymentId: Int): List<PaymentApplyLine> = api.fetchPaymentApplyLines(paymentId)

    suspend fun post(body: PostPaymentRequest): PostPaymentResponse = api.postPayment(body)
}
