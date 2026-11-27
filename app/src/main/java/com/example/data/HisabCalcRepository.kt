package com.example.data

import com.example.domain.CalendarDate
import com.example.domain.DateAndAgeEngine
import com.example.domain.ScheduleFrequency
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import java.util.UUID

class HisabCalcRepository(
    private val dao: HisabCalcDao,
    private val cloudSync: CloudSyncService? = null
) {
    val isSyncing: StateFlow<Boolean>? = cloudSync?.isSyncing

    fun observeCalcHistory(): Flow<SyncSnapshot<CalcHistoryEntry>> =
        dao.observeCalcHistory().map { SyncSnapshot(items = it, isFromCache = true) }

    fun observeParties(): Flow<SyncSnapshot<KhataParty>> =
        dao.observeParties().map { SyncSnapshot(items = it, isFromCache = true) }

    fun observeTransactions(): Flow<SyncSnapshot<LedgerTransaction>> =
        dao.observeTransactions().map { SyncSnapshot(items = it, isFromCache = true) }

    fun observeSchedules(): Flow<SyncSnapshot<PaymentSchedule>> =
        dao.observeSchedules().map { SyncSnapshot(items = it, isFromCache = true) }

    suspend fun syncWithCloudIfSignedIn(): Result<Unit> {
        return cloudSync?.syncAllIfSignedIn() ?: Result.success(Unit)
    }

    // --- CALCULATOR HISTORY ---

    suspend fun saveCalcHistory(
        expression: String,
        result: String,
        angleMode: String
    ): Result<Unit> = try {
        val exprTrim = expression.trim().take(200)
        val resTrim = result.trim().take(100)
        require(exprTrim.isNotEmpty() && resTrim.isNotEmpty()) { "Expression and result must not be empty." }
        val now = System.currentTimeMillis()
        val entry = CalcHistoryEntry(
            id = UUID.randomUUID().toString(),
            expression = exprTrim,
            result = resTrim,
            angleMode = if (angleMode == "RAD") "RAD" else "DEG",
            createdAtMs = now,
            updatedAtMs = now
        )
        dao.insertCalcHistory(entry)
        cloudSync?.pushCalcHistory(entry)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteCalcHistoryEntry(entryId: String): Result<Unit> = try {
        dao.deleteCalcHistoryById(entryId)
        cloudSync?.deleteCalcHistory(entryId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun clearCalcHistory(entryIds: List<String>): Result<Unit> = try {
        dao.clearAllCalcHistory()
        entryIds.forEach { id -> cloudSync?.deleteCalcHistory(id) }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- KHATABOOK PARTIES ---

    suspend fun addParty(
        name: String,
        phone: String?,
        category: PartyCategory,
        notes: String?
    ): Result<String> = try {
        val cleanName = name.trim()
        require(cleanName.length in 1..80) { "Party name must be 1–80 characters." }
        val now = System.currentTimeMillis()
        val party = KhataParty(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            phone = phone?.trim()?.takeIf { it.isNotEmpty() }?.take(30),
            category = category.name,
            netBalanceCents = 0L,
            totalGivenCents = 0L,
            totalGotCents = 0L,
            notes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(200),
            createdAtMs = now,
            updatedAtMs = now
        )
        dao.upsertParty(party)
        cloudSync?.pushParty(party)
        Result.success(party.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteParty(partyId: String, partyTxIds: List<String>): Result<Unit> = try {
        dao.deletePartyWithTransactions(partyId)
        cloudSync?.deletePartyAndTxs(partyId, partyTxIds)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- LEDGER TRANSACTIONS ---

    suspend fun addTransaction(
        party: KhataParty?,
        txType: TxType,
        amountCents: Long,
        category: String,
        note: String?,
        txDateEpochMs: Long
    ): Result<Unit> = try {
        require(amountCents in 1L..100_000_000_000L) { "Amount must be greater than zero." }
        val now = System.currentTimeMillis()
        val tx = LedgerTransaction(
            id = UUID.randomUUID().toString(),
            partyId = party?.id?.takeIf { it.isNotBlank() },
            partyName = party?.name?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
            txType = txType.name,
            amountCents = amountCents,
            category = category.trim().ifEmpty { "General" }.take(40),
            note = note?.trim()?.takeIf { it.isNotEmpty() }?.take(200),
            txDateEpochMs = txDateEpochMs.coerceAtLeast(0L),
            createdAtMs = now,
            updatedAtMs = now
        )
        dao.addTransactionAndAdjustParty(tx)
        val updatedParty = tx.partyId?.let { dao.getPartyById(it) }
        cloudSync?.pushTransactionAndUpdatedParty(tx, updatedParty)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteTransaction(tx: LedgerTransaction): Result<Unit> = try {
        dao.deleteTransactionAndReverseParty(tx)
        val updatedParty = tx.partyId?.let { dao.getPartyById(it) }
        cloudSync?.deleteTransactionAndUpdatedParty(tx.id, updatedParty)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- RECURRING PAYMENT SCHEDULES ---

    suspend fun addPaymentSchedule(
        title: String,
        party: KhataParty?,
        amountCents: Long,
        direction: ScheduleDirection,
        frequency: ScheduleFrequency,
        customIntervalDays: Long,
        startDateIso: String,
        totalInstallments: Long
    ): Result<Unit> = try {
        val cleanTitle = title.trim()
        require(cleanTitle.length in 1..80) { "Schedule title must be 1–80 characters." }
        require(amountCents in 1L..100_000_000_000L) { "Amount must be greater than zero." }
        require(CalendarDate.fromIso(startDateIso) != null) { "Invalid start date." }
        val now = System.currentTimeMillis()
        val schedule = PaymentSchedule(
            id = UUID.randomUUID().toString(),
            title = cleanTitle,
            partyId = party?.id?.takeIf { it.isNotBlank() },
            partyName = party?.name?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
            amountCents = amountCents,
            direction = direction.name,
            frequency = frequency.name,
            customIntervalDays = customIntervalDays.coerceIn(1L, 3650L),
            startDateIso = startDateIso,
            nextDueDateIso = startDateIso,
            totalInstallments = totalInstallments.coerceIn(0L, 360L),
            paidInstallments = 0L,
            active = true,
            createdAtMs = now,
            updatedAtMs = now
        )
        dao.upsertSchedule(schedule)
        cloudSync?.pushSchedule(schedule)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun markSchedulePaidAndLog(
        schedule: PaymentSchedule,
        linkedPartyExists: Boolean
    ): Result<Unit> = try {
        val currentDue = CalendarDate.fromIso(schedule.nextDueDateIso) ?: CalendarDate.today()
        val nextDue = DateAndAgeEngine.advanceDate(
            baseDate = currentDue,
            frequency = schedule.frequencyEnum(),
            customIntervalDays = schedule.customIntervalDays.toInt(),
            stepIndex = 1
        )
        val newPaidCount = (schedule.paidInstallments + 1L).coerceAtMost(360L)
        val stillActive = schedule.totalInstallments == 0L || newPaidCount < schedule.totalInstallments
        val now = System.currentTimeMillis()

        val updatedSchedule = schedule.copy(
            nextDueDateIso = nextDue.toIso(),
            paidInstallments = newPaidCount,
            active = stillActive,
            updatedAtMs = now
        )
        val txType = if (schedule.directionEnum() == ScheduleDirection.RECEIVABLE) TxType.GOT else TxType.GAVE
        val partyId = schedule.partyId?.takeIf { it.isNotBlank() && linkedPartyExists }
        val tx = LedgerTransaction(
            id = UUID.randomUUID().toString(),
            partyId = partyId,
            partyName = schedule.partyName?.takeIf { it.isNotBlank() }?.take(80),
            txType = txType.name,
            amountCents = schedule.amountCents,
            category = "Scheduled",
            note = "${schedule.title} (Installment #$newPaidCount)",
            txDateEpochMs = now,
            createdAtMs = now,
            updatedAtMs = now
        )
        dao.markSchedulePaidAndLogTransaction(updatedSchedule, tx)
        cloudSync?.pushSchedule(updatedSchedule)
        val updatedParty = partyId?.let { dao.getPartyById(it) }
        cloudSync?.pushTransactionAndUpdatedParty(tx, updatedParty)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteSchedule(scheduleId: String): Result<Unit> = try {
        dao.deleteScheduleById(scheduleId)
        cloudSync?.deleteSchedule(scheduleId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- BACKUP EXPORT / IMPORT ---

    suspend fun exportBackupJson(): Result<String> = try {
        val payload = BackupPayload(
            history = dao.getAllCalcHistoryOnce(),
            parties = dao.getAllPartiesOnce(),
            transactions = dao.getAllTransactionsOnce(),
            schedules = dao.getAllSchedulesOnce()
        )
        Result.success(BackupManager.serializeToJson(payload))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun importBackupJson(jsonText: String): Result<Int> = try {
        val payload = BackupManager.parseFromJson(jsonText)
        dao.importAllData(
            history = payload.history,
            parties = payload.parties,
            transactions = payload.transactions,
            schedules = payload.schedules
        )
        val count = payload.history.size + payload.parties.size + payload.transactions.size + payload.schedules.size
        cloudSync?.syncAllIfSignedIn()
        Result.success(count)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
