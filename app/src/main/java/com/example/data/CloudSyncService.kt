package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

object FirestoreInstanceProvider {
    @Volatile
    private var configured = false

    fun get(context: Context): FirebaseFirestore {
        val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        if (!configured) {
            synchronized(this) {
                if (!configured) {
                    try {
                        val settings = FirebaseFirestoreSettings.Builder()
                            .setLocalCacheSettings(
                                PersistentCacheSettings.newBuilder()
                                    .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                                    .build()
                            )
                            .build()
                        db.firestoreSettings = settings
                    } catch (_: IllegalStateException) {
                    }
                    configured = true
                }
            }
        }
        return db
    }
}

class CloudSyncService(
    private val db: FirebaseFirestore,
    private val dao: HisabCalcDao,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context, dao: HisabCalcDao) : this(
        FirestoreInstanceProvider.get(context),
        dao
    )

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private fun activeUid(): String? = auth.currentUser?.uid?.takeIf { it.isNotBlank() }

    suspend fun syncAllIfSignedIn(): Result<Unit> {
        val uid = activeUid() ?: return Result.success(Unit)
        _isSyncing.value = true
        return try {
            // 1. Push local records to Firestore
            val localHistory = dao.getAllCalcHistoryOnce()
            val localParties = dao.getAllPartiesOnce()
            val localTxs = dao.getAllTransactionsOnce()
            val localSchedules = dao.getAllSchedulesOnce()

            localHistory.forEach { pushCalcHistoryInternal(uid, it) }
            localParties.forEach { pushPartyInternal(uid, it) }
            localTxs.forEach { pushTransactionInternal(uid, it) }
            localSchedules.forEach { pushScheduleInternal(uid, it) }

            // 2. Pull remote records and merge into Room
            val remoteHistorySnap = db.collection("users").document(uid).collection("calc_history").get().await()
            val remotePartiesSnap = db.collection("users").document(uid).collection("khata_parties").get().await()
            val remoteTxsSnap = db.collection("users").document(uid).collection("ledger_transactions").get().await()
            val remoteSchedulesSnap = db.collection("users").document(uid).collection("payment_schedules").get().await()

            val localPartyMap = localParties.associateBy { it.id }
            val localTxIds = localTxs.mapTo(mutableSetOf()) { it.id }
            val localHistoryIds = localHistory.mapTo(mutableSetOf()) { it.id }
            val localSchedMap = localSchedules.associateBy { it.id }

            val historyToImport = remoteHistorySnap.documents.mapNotNull { doc ->
                if (doc.id in localHistoryIds) null else docToCalcHistory(doc)
            }
            val partiesToImport = remotePartiesSnap.documents.mapNotNull { doc ->
                val remote = docToParty(doc) ?: return@mapNotNull null
                val local = localPartyMap[remote.id]
                if (local == null || remote.updatedAtMs > local.updatedAtMs) remote else null
            }
            val txsToImport = remoteTxsSnap.documents.mapNotNull { doc ->
                if (doc.id in localTxIds) null else docToTransaction(doc)
            }
            val schedulesToImport = remoteSchedulesSnap.documents.mapNotNull { doc ->
                val remote = docToSchedule(doc) ?: return@mapNotNull null
                val local = localSchedMap[remote.id]
                if (local == null || remote.updatedAtMs > local.updatedAtMs) remote else null
            }

            dao.importAllData(
                history = historyToImport,
                parties = partiesToImport,
                transactions = txsToImport,
                schedules = schedulesToImport
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        } finally {
            _isSyncing.value = false
        }
    }

    suspend fun pushCalcHistory(entry: CalcHistoryEntry) {
        val uid = activeUid() ?: return
        try {
            pushCalcHistoryInternal(uid, entry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/calc_history/${entry.id}")
        }
    }

    suspend fun deleteCalcHistory(entryId: String) {
        val uid = activeUid() ?: return
        try {
            db.collection("users").document(uid).collection("calc_history").document(entryId).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/calc_history/$entryId")
        }
    }

    suspend fun pushParty(party: KhataParty) {
        val uid = activeUid() ?: return
        try {
            pushPartyInternal(uid, party)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/khata_parties/${party.id}")
        }
    }

    suspend fun deletePartyAndTxs(partyId: String, txIds: List<String>) {
        val uid = activeUid() ?: return
        try {
            val batch = db.batch()
            batch.delete(db.collection("users").document(uid).collection("khata_parties").document(partyId))
            txIds.take(400).forEach { id ->
                batch.delete(db.collection("users").document(uid).collection("ledger_transactions").document(id))
            }
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/khata_parties/$partyId")
        }
    }

    suspend fun pushTransactionAndUpdatedParty(tx: LedgerTransaction, updatedParty: KhataParty?) {
        val uid = activeUid() ?: return
        try {
            pushTransactionInternal(uid, tx)
            if (updatedParty != null) {
                pushPartyInternal(uid, updatedParty)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/ledger_transactions/${tx.id}")
        }
    }

    suspend fun deleteTransactionAndUpdatedParty(txId: String, updatedParty: KhataParty?) {
        val uid = activeUid() ?: return
        try {
            db.collection("users").document(uid).collection("ledger_transactions").document(txId).delete().await()
            if (updatedParty != null) {
                pushPartyInternal(uid, updatedParty)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/ledger_transactions/$txId")
        }
    }

    suspend fun pushSchedule(schedule: PaymentSchedule) {
        val uid = activeUid() ?: return
        try {
            pushScheduleInternal(uid, schedule)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/payment_schedules/${schedule.id}")
        }
    }

    suspend fun deleteSchedule(scheduleId: String) {
        val uid = activeUid() ?: return
        try {
            db.collection("users").document(uid).collection("payment_schedules").document(scheduleId).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/payment_schedules/$scheduleId")
        }
    }

    // --- INTERNAL FIRESTORE SERIALIZATION (1:1 PARITY WITH firestore.rules) ---

    private suspend fun pushCalcHistoryInternal(uid: String, entry: CalcHistoryEntry) {
        val ref = db.collection("users").document(uid).collection("calc_history").document(entry.id)
        val createPayload = mapOf(
            "userId" to uid,
            "expression" to entry.expression.take(200),
            "result" to entry.result.take(100),
            "angleMode" to if (entry.angleMode == "RAD") "RAD" else "DEG",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        upsertDocument(
            ref = ref,
            updatePayload = mapOf(
                "expression" to entry.expression.take(200),
                "result" to entry.result.take(100),
                "angleMode" to if (entry.angleMode == "RAD") "RAD" else "DEG",
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            createPayload = createPayload
        )
    }

    private suspend fun pushPartyInternal(uid: String, party: KhataParty) {
        val ref = db.collection("users").document(uid).collection("khata_parties").document(party.id)
        val updatePayload = buildMap<String, Any> {
            put("name", party.name.take(80))
            party.phone?.takeIf { it.isNotBlank() }?.take(30)?.let { put("phone", it) }
            put("category", party.categoryEnum().name)
            put("netBalanceCents", party.netBalanceCents)
            put("totalGivenCents", party.totalGivenCents.coerceAtLeast(0L))
            put("totalGotCents", party.totalGotCents.coerceAtLeast(0L))
            party.notes?.takeIf { it.isNotBlank() }?.take(200)?.let { put("notes", it) }
            put("updatedAt", FieldValue.serverTimestamp())
        }

        val createPayload = updatePayload + mapOf(
            "userId" to uid,
            "createdAt" to FieldValue.serverTimestamp()
        )
        upsertDocument(ref, updatePayload, createPayload)
    }

    private suspend fun pushTransactionInternal(uid: String, tx: LedgerTransaction) {
        val ref = db.collection("users").document(uid).collection("ledger_transactions").document(tx.id)
        val updatePayload = buildMap<String, Any> {
            tx.partyId?.takeIf { it.isNotBlank() }?.let { put("partyId", it) }
            tx.partyName?.takeIf { it.isNotBlank() }?.take(80)?.let { put("partyName", it) }
            put("txType", tx.txTypeEnum().name)
            put("amountCents", tx.amountCents.coerceAtLeast(1L))
            put("category", tx.category.ifBlank { "General" }.take(40))
            tx.note?.takeIf { it.isNotBlank() }?.take(200)?.let { put("note", it) }
            put("txDateEpochMs", tx.txDateEpochMs.coerceAtLeast(0L))
            put("updatedAt", FieldValue.serverTimestamp())
        }

        val createPayload = updatePayload + mapOf(
            "userId" to uid,
            "createdAt" to FieldValue.serverTimestamp()
        )
        upsertDocument(ref, updatePayload, createPayload)
    }

    private suspend fun pushScheduleInternal(uid: String, sched: PaymentSchedule) {
        val ref = db.collection("users").document(uid).collection("payment_schedules").document(sched.id)
        val updatePayload = buildMap<String, Any> {
            put("title", sched.title.take(80))
            sched.partyId?.takeIf { it.isNotBlank() }?.let { put("partyId", it) }
            sched.partyName?.takeIf { it.isNotBlank() }?.take(80)?.let { put("partyName", it) }
            put("amountCents", sched.amountCents.coerceAtLeast(1L))
            put("direction", sched.directionEnum().name)
            put("frequency", sched.frequencyEnum().name)
            put("customIntervalDays", sched.customIntervalDays.coerceIn(1L, 3650L))
            put("startDateIso", sched.startDateIso)
            put("nextDueDateIso", sched.nextDueDateIso)
            put("totalInstallments", sched.totalInstallments.coerceIn(0L, 360L))
            put("paidInstallments", sched.paidInstallments.coerceIn(0L, 360L))
            put("active", sched.active)
            put("updatedAt", FieldValue.serverTimestamp())
        }

        val createPayload = updatePayload + mapOf(
            "userId" to uid,
            "createdAt" to FieldValue.serverTimestamp()
        )
        upsertDocument(ref, updatePayload, createPayload)
    }

    private suspend fun upsertDocument(
        ref: com.google.firebase.firestore.DocumentReference,
        updatePayload: Map<String, Any>,
        createPayload: Map<String, Any>
    ) {
        try {
            ref.update(updatePayload).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                ref.set(createPayload).await()
            } else {
                throw e
            }
        }
    }

    private fun docToCalcHistory(doc: DocumentSnapshot): CalcHistoryEntry? {
        val expr = doc.getString("expression") ?: return null
        val res = doc.getString("result") ?: return null
        val created = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: System.currentTimeMillis()
        val updated = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: created
        return CalcHistoryEntry(
            id = doc.id,
            expression = expr,
            result = res,
            angleMode = doc.getString("angleMode") ?: "DEG",
            createdAtMs = created,
            updatedAtMs = updated
        )
    }

    private fun docToParty(doc: DocumentSnapshot): KhataParty? {
        val name = doc.getString("name") ?: return null
        val created = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: System.currentTimeMillis()
        val updated = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: created
        return KhataParty(
            id = doc.id,
            name = name,
            phone = doc.getString("phone"),
            category = doc.getString("category") ?: PartyCategory.CUSTOMER.name,
            netBalanceCents = doc.getLong("netBalanceCents") ?: 0L,
            totalGivenCents = doc.getLong("totalGivenCents") ?: 0L,
            totalGotCents = doc.getLong("totalGotCents") ?: 0L,
            notes = doc.getString("notes"),
            createdAtMs = created,
            updatedAtMs = updated
        )
    }

    private fun docToTransaction(doc: DocumentSnapshot): LedgerTransaction? {
        val amount = doc.getLong("amountCents") ?: return null
        val created = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: System.currentTimeMillis()
        val updated = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: created
        return LedgerTransaction(
            id = doc.id,
            partyId = doc.getString("partyId"),
            partyName = doc.getString("partyName"),
            txType = doc.getString("txType") ?: TxType.GAVE.name,
            amountCents = amount,
            category = doc.getString("category") ?: "General",
            note = doc.getString("note"),
            txDateEpochMs = doc.getLong("txDateEpochMs") ?: created,
            createdAtMs = created,
            updatedAtMs = updated
        )
    }

    private fun docToSchedule(doc: DocumentSnapshot): PaymentSchedule? {
        val title = doc.getString("title") ?: return null
        val amount = doc.getLong("amountCents") ?: return null
        val created = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: System.currentTimeMillis()
        val updated = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: created
        return PaymentSchedule(
            id = doc.id,
            title = title,
            partyId = doc.getString("partyId"),
            partyName = doc.getString("partyName"),
            amountCents = amount,
            direction = doc.getString("direction") ?: ScheduleDirection.PAYABLE.name,
            frequency = doc.getString("frequency") ?: "MONTHLY",
            customIntervalDays = doc.getLong("customIntervalDays") ?: 30L,
            startDateIso = doc.getString("startDateIso") ?: "",
            nextDueDateIso = doc.getString("nextDueDateIso") ?: "",
            totalInstallments = doc.getLong("totalInstallments") ?: 0L,
            paidInstallments = doc.getLong("paidInstallments") ?: 0L,
            active = doc.getBoolean("active") ?: true,
            createdAtMs = created,
            updatedAtMs = updated
        )
    }
}
