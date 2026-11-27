package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface HisabCalcDao {

    // --- CALCULATION HISTORY ---
    @Query("SELECT * FROM calc_history ORDER BY createdAtMs DESC LIMIT 200")
    fun observeCalcHistory(): Flow<List<CalcHistoryEntry>>

    @Query("SELECT * FROM calc_history")
    suspend fun getAllCalcHistoryOnce(): List<CalcHistoryEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCalcHistory(entry: CalcHistoryEntry)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCalcHistoryBatch(entries: List<CalcHistoryEntry>)

    @Query("DELETE FROM calc_history WHERE id = :entryId")
    suspend fun deleteCalcHistoryById(entryId: String)

    @Query("DELETE FROM calc_history")
    suspend fun clearAllCalcHistory()

    // --- KHATABOOK PARTIES ---
    @Query("SELECT * FROM khata_parties ORDER BY updatedAtMs DESC")
    fun observeParties(): Flow<List<KhataParty>>

    @Query("SELECT * FROM khata_parties")
    suspend fun getAllPartiesOnce(): List<KhataParty>

    @Query("SELECT * FROM khata_parties WHERE id = :partyId LIMIT 1")
    suspend fun getPartyById(partyId: String): KhataParty?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParty(party: KhataParty)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParties(parties: List<KhataParty>)

    @Query("DELETE FROM khata_parties WHERE id = :partyId")
    suspend fun deletePartyById(partyId: String)

    @Query(
        "UPDATE khata_parties SET " +
            "netBalanceCents = netBalanceCents + :netDelta, " +
            "totalGivenCents = MAX(0, totalGivenCents + :givenDelta), " +
            "totalGotCents = MAX(0, totalGotCents + :gotDelta), " +
            "updatedAtMs = :nowMs " +
            "WHERE id = :partyId"
    )
    suspend fun adjustPartyBalance(
        partyId: String,
        netDelta: Long,
        givenDelta: Long,
        gotDelta: Long,
        nowMs: Long
    )

    // --- LEDGER TRANSACTIONS ---
    @Query("SELECT * FROM ledger_transactions ORDER BY txDateEpochMs DESC, createdAtMs DESC LIMIT 500")
    fun observeTransactions(): Flow<List<LedgerTransaction>>

    @Query("SELECT * FROM ledger_transactions")
    suspend fun getAllTransactionsOnce(): List<LedgerTransaction>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(tx: LedgerTransaction)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(txs: List<LedgerTransaction>)

    @Query("DELETE FROM ledger_transactions WHERE id = :txId")
    suspend fun deleteTransactionById(txId: String)

    @Query("DELETE FROM ledger_transactions WHERE partyId = :partyId")
    suspend fun deleteTransactionsForParty(partyId: String)

    // --- PAYMENT SCHEDULES ---
    @Query("SELECT * FROM payment_schedules ORDER BY nextDueDateIso ASC")
    fun observeSchedules(): Flow<List<PaymentSchedule>>

    @Query("SELECT * FROM payment_schedules")
    suspend fun getAllSchedulesOnce(): List<PaymentSchedule>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedule(schedule: PaymentSchedule)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedules(schedules: List<PaymentSchedule>)

    @Query("DELETE FROM payment_schedules WHERE id = :scheduleId")
    suspend fun deleteScheduleById(scheduleId: String)

    // --- ATOMIC COMPOSITE TRANSACTIONS ---
    @Transaction
    suspend fun addTransactionAndAdjustParty(tx: LedgerTransaction) {
        upsertTransaction(tx)
        val pid = tx.partyId
        if (!pid.isNullOrBlank()) {
            val isGave = tx.txTypeEnum() == TxType.GAVE
            val netDelta = if (isGave) tx.amountCents else -tx.amountCents
            val givenDelta = if (isGave) tx.amountCents else 0L
            val gotDelta = if (!isGave) tx.amountCents else 0L
            adjustPartyBalance(pid, netDelta, givenDelta, gotDelta, System.currentTimeMillis())
        }
    }

    @Transaction
    suspend fun deleteTransactionAndReverseParty(tx: LedgerTransaction) {
        deleteTransactionById(tx.id)
        val pid = tx.partyId
        if (!pid.isNullOrBlank() && tx.amountCents > 0L) {
            val isGave = tx.txTypeEnum() == TxType.GAVE
            val netReversal = if (isGave) -tx.amountCents else tx.amountCents
            val givenReversal = if (isGave) -tx.amountCents else 0L
            val gotReversal = if (!isGave) -tx.amountCents else 0L
            adjustPartyBalance(pid, netReversal, givenReversal, gotReversal, System.currentTimeMillis())
        }
    }

    @Transaction
    suspend fun deletePartyWithTransactions(partyId: String) {
        deleteTransactionsForParty(partyId)
        deletePartyById(partyId)
    }

    @Transaction
    suspend fun markSchedulePaidAndLogTransaction(
        updatedSchedule: PaymentSchedule,
        tx: LedgerTransaction
    ) {
        upsertSchedule(updatedSchedule)
        addTransactionAndAdjustParty(tx)
    }

    @Transaction
    suspend fun importAllData(
        history: List<CalcHistoryEntry>,
        parties: List<KhataParty>,
        transactions: List<LedgerTransaction>,
        schedules: List<PaymentSchedule>
    ) {
        if (history.isNotEmpty()) insertCalcHistoryBatch(history)
        if (parties.isNotEmpty()) upsertParties(parties)
        if (transactions.isNotEmpty()) upsertTransactions(transactions)
        if (schedules.isNotEmpty()) upsertSchedules(schedules)
    }
}
