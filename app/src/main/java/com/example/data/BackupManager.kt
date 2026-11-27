package com.example.data

import com.example.domain.CalendarDate
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val history: List<CalcHistoryEntry>,
    val parties: List<KhataParty>,
    val transactions: List<LedgerTransaction>,
    val schedules: List<PaymentSchedule>
)

object BackupManager {

    fun serializeToJson(payload: BackupPayload): String {
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("exportedAtMs", System.currentTimeMillis())

        val historyArr = JSONArray()
        payload.history.forEach { e ->
            historyArr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("expression", e.expression)
                    put("result", e.result)
                    put("angleMode", e.angleMode)
                    put("createdAtMs", e.createdAtMs)
                    put("updatedAtMs", e.updatedAtMs)
                }
            )
        }
        root.put("calcHistory", historyArr)

        val partiesArr = JSONArray()
        payload.parties.forEach { p ->
            partiesArr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    if (p.phone != null) put("phone", p.phone)
                    put("category", p.category)
                    put("netBalanceCents", p.netBalanceCents)
                    put("totalGivenCents", p.totalGivenCents)
                    put("totalGotCents", p.totalGotCents)
                    if (p.notes != null) put("notes", p.notes)
                    put("createdAtMs", p.createdAtMs)
                    put("updatedAtMs", p.updatedAtMs)
                }
            )
        }
        root.put("khataParties", partiesArr)

        val txArr = JSONArray()
        payload.transactions.forEach { tx ->
            txArr.put(
                JSONObject().apply {
                    put("id", tx.id)
                    if (tx.partyId != null) put("partyId", tx.partyId)
                    if (tx.partyName != null) put("partyName", tx.partyName)
                    put("txType", tx.txType)
                    put("amountCents", tx.amountCents)
                    put("category", tx.category)
                    if (tx.note != null) put("note", tx.note)
                    put("txDateEpochMs", tx.txDateEpochMs)
                    put("createdAtMs", tx.createdAtMs)
                    put("updatedAtMs", tx.updatedAtMs)
                }
            )
        }
        root.put("ledgerTransactions", txArr)

        val schedArr = JSONArray()
        payload.schedules.forEach { s ->
            schedArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    if (s.partyId != null) put("partyId", s.partyId)
                    if (s.partyName != null) put("partyName", s.partyName)
                    put("amountCents", s.amountCents)
                    put("direction", s.direction)
                    put("frequency", s.frequency)
                    put("customIntervalDays", s.customIntervalDays)
                    put("startDateIso", s.startDateIso)
                    put("nextDueDateIso", s.nextDueDateIso)
                    put("totalInstallments", s.totalInstallments)
                    put("paidInstallments", s.paidInstallments)
                    put("active", s.active)
                    put("createdAtMs", s.createdAtMs)
                    put("updatedAtMs", s.updatedAtMs)
                }
            )
        }
        root.put("paymentSchedules", schedArr)

        return root.toString(2)
    }

    fun parseFromJson(jsonText: String): BackupPayload {
        val root = JSONObject(jsonText)

        val history = mutableListOf<CalcHistoryEntry>()
        val historyArr = root.optJSONArray("calcHistory") ?: JSONArray()
        for (i in 0 until historyArr.length()) {
            val obj = historyArr.getJSONObject(i)
            val id = obj.optString("id")
            val expr = obj.optString("expression")
            val res = obj.optString("result")
            if (id.isNotBlank() && expr.isNotBlank() && res.isNotBlank()) {
                history.add(
                    CalcHistoryEntry(
                        id = id,
                        expression = expr.take(200),
                        result = res.take(100),
                        angleMode = if (obj.optString("angleMode") == "RAD") "RAD" else "DEG",
                        createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
                        updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
                    )
                )
            }
        }

        val parties = mutableListOf<KhataParty>()
        val partiesArr = root.optJSONArray("khataParties") ?: JSONArray()
        for (i in 0 until partiesArr.length()) {
            val obj = partiesArr.getJSONObject(i)
            val id = obj.optString("id")
            val name = obj.optString("name")
            if (id.isNotBlank() && name.isNotBlank()) {
                parties.add(
                    KhataParty(
                        id = id,
                        name = name.take(80),
                        phone = obj.optString("phone").takeIf { it.isNotBlank() }?.take(30),
                        category = PartyCategory.fromRaw(obj.optString("category")).name,
                        netBalanceCents = obj.optLong("netBalanceCents", 0L),
                        totalGivenCents = obj.optLong("totalGivenCents", 0L).coerceAtLeast(0L),
                        totalGotCents = obj.optLong("totalGotCents", 0L).coerceAtLeast(0L),
                        notes = obj.optString("notes").takeIf { it.isNotBlank() }?.take(200),
                        createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
                        updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
                    )
                )
            }
        }

        val transactions = mutableListOf<LedgerTransaction>()
        val txArr = root.optJSONArray("ledgerTransactions") ?: JSONArray()
        for (i in 0 until txArr.length()) {
            val obj = txArr.getJSONObject(i)
            val id = obj.optString("id")
            val amount = obj.optLong("amountCents", 0L)
            if (id.isNotBlank() && amount > 0L) {
                transactions.add(
                    LedgerTransaction(
                        id = id,
                        partyId = obj.optString("partyId").takeIf { it.isNotBlank() },
                        partyName = obj.optString("partyName").takeIf { it.isNotBlank() }?.take(80),
                        txType = TxType.fromRaw(obj.optString("txType")).name,
                        amountCents = amount,
                        category = obj.optString("category", "General").ifBlank { "General" }.take(40),
                        note = obj.optString("note").takeIf { it.isNotBlank() }?.take(200),
                        txDateEpochMs = obj.optLong("txDateEpochMs", System.currentTimeMillis()),
                        createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
                        updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
                    )
                )
            }
        }

        val schedules = mutableListOf<PaymentSchedule>()
        val schedArr = root.optJSONArray("paymentSchedules") ?: JSONArray()
        for (i in 0 until schedArr.length()) {
            val obj = schedArr.getJSONObject(i)
            val id = obj.optString("id")
            val title = obj.optString("title")
            val amount = obj.optLong("amountCents", 0L)
            val todayIso = CalendarDate.today().toIso()
            val startIso = CalendarDate.fromIso(obj.optString("startDateIso"))?.toIso() ?: todayIso
            val nextIso = CalendarDate.fromIso(obj.optString("nextDueDateIso"))?.toIso() ?: startIso
            if (id.isNotBlank() && title.isNotBlank() && amount > 0L) {
                schedules.add(
                    PaymentSchedule(
                        id = id,
                        title = title.take(80),
                        partyId = obj.optString("partyId").takeIf { it.isNotBlank() },
                        partyName = obj.optString("partyName").takeIf { it.isNotBlank() }?.take(80),
                        amountCents = amount,
                        direction = ScheduleDirection.fromRaw(obj.optString("direction")).name,
                        frequency = obj.optString("frequency", "MONTHLY"),
                        customIntervalDays = obj.optLong("customIntervalDays", 30L).coerceIn(1L, 3650L),
                        startDateIso = startIso,
                        nextDueDateIso = nextIso,
                        totalInstallments = obj.optLong("totalInstallments", 0L).coerceIn(0L, 360L),
                        paidInstallments = obj.optLong("paidInstallments", 0L).coerceIn(0L, 360L),
                        active = obj.optBoolean("active", true),
                        createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
                        updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
                    )
                )
            }
        }

        return BackupPayload(
            history = history,
            parties = parties,
            transactions = transactions,
            schedules = schedules
        )
    }
}
