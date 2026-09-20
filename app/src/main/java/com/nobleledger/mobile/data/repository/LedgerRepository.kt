package com.nobleledger.mobile.data.repository

import com.nobleledger.mobile.data.model.*
import com.nobleledger.mobile.data.remote.NobleApiException
import com.nobleledger.mobile.data.remote.NobleLedgerApi
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Chart of accounts, journals, templates and evidence — the GL core.
 */
@Singleton
class LedgerRepository @Inject constructor(
    private val api: NobleLedgerApi,
) {
    suspend fun accounts(): List<Account> = api.fetchAccountList()
    suspend fun glAccounts(): List<GLAccountRef> = api.fetchGlAccounts()
    suspend fun funds(): List<FundRef> = api.fetchFunds()

    suspend fun journalHeaders(): List<JournalHeader> = api.fetchJournalHeaders()
    suspend fun journalHeader(id: Int): JournalHeader = api.fetchJournalHeaderById(id)
    suspend fun journalDetails(journalId: Int): List<JournalDetail> = api.fetchJournalDetails(journalId)
    suspend fun openJournalDetails(): List<JournalDetail> = api.fetchOpenJournalDetails()
    suspend fun latestJournal(): JournalEntry = api.fetchLatestJournal()
    suspend fun lastJournalNumber(): Int = api.fetchLastJournalNumber()

    suspend fun journalById(id: Int): JournalEntry =
        api.fetchJournalById(DeleteJournalRequest(id)).firstOrNull()
            ?: throw NobleApiException.Server(404, "Journal not found.")

    suspend fun createJournalHeader(body: CreateJournalHeaderRequest): Int =
        api.createJournalHeader(body)["journal_id"]?.jsonPrimitive?.intOrNull ?: 0

    suspend fun createFullJournal(body: CreateFullJournalRequest) = api.createFullJournal(body)
    suspend fun updateJournal(body: CreateFullJournalRequest) = api.updateJournalEntry(body)
    suspend fun createJournalDetail(body: CreateJournalDetailRequest) = api.createJournalDetail(body)
    suspend fun bookJournal(body: BookJournalRequest) = api.bookJournalEntry(body)
    suspend fun closeJournal(body: CloseJournalRequest) = api.closeJournalEntry(body)
    suspend fun deleteJournal(id: Int) = api.deleteJournalEntry(DeleteJournalRequest(id))
    suspend fun cloneJournal(body: CloneJournalRequest) = api.cloneJournalEntry(body)

    suspend fun journalsByPeriod(period: Int, periodYear: Int): List<JournalHeader> =
        api.fetchJournalsByPeriod(JournalsByPeriodRequest(period, periodYear))

    suspend fun journalsByDate(start: LocalDate, end: LocalDate): List<JournalHeader> =
        api.fetchJournalsByDate(JournalsByDateRequest(start.toString(), end.toString()))

    suspend fun transactionsByAccount(child: Int, period: Int, periodYear: Int): List<JournalDetail> =
        api.fetchTransactionsByAccount(TransactionsByAccountRequest(child, period, periodYear))

    suspend fun templates(): List<JournalTemplate> = api.fetchTemplates()
    suspend fun template(reference: Int): JournalTemplate = api.fetchTemplate(reference)

    suspend fun evidenceByJournal(journalId: Int): List<GlEvidence> = api.fetchEvidenceByJournal(journalId)
    suspend fun createEvidence(body: CreateEvidenceRequest) = api.createEvidence(body)

    /** Close up to 200 journals; per-row results (already-closed counts as success). */
    suspend fun bulkCloseJournals(journalIds: List<Int>): BulkJournalResponse =
        api.bulkCloseJournalEntries(BulkCloseJournalsRequest(journalIds))

    /** Book up to 200 journals into a period. Per-row separation-of-duties results. */
    suspend fun bulkBookJournals(journalIds: List<Int>, period: Int, periodYear: Int): BulkJournalResponse =
        api.bulkBookJournalEntries(BulkBookJournalsRequest(journalIds, period, periodYear))

    suspend fun approvalHistory(journalId: Int): ApprovalHistory =
        api.fetchJournalApprovalHistory(journalId)

    suspend fun currentActivePeriod(): CurrentPeriod = api.fetchCurrentActivePeriod()

    /**
     * The fiscal year to report on: the server's active period when it can be
     * read, otherwise the calendar year.
     */
    suspend fun currentFiscalYear(): Int =
        runCatching { api.fetchCurrentActivePeriod().periodYear }
            .getOrElse { LocalDate.now().year }
}
