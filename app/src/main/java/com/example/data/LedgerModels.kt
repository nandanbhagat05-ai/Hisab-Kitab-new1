package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.ScheduleFrequency
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

@Entity(tableName = "calc_history")
data class CalcHistoryEntry(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val expression: String = "",
    val result: String = "",
    val angleMode: String = "DEG",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

enum class PartyCategory(val label: String) {
    CUSTOMER("Customer"),
    SUPPLIER("Supplier"),
    PERSONAL("Personal");

    companion object {
        fun fromRaw(raw: String): PartyCategory =
            entries.firstOrNull { it.name == raw } ?: CUSTOMER
    }
}

@Entity(tableName = "khata_parties")
data class KhataParty(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val phone: String? = null,
    val category: String = PartyCategory.CUSTOMER.name,
    val netBalanceCents: Long = 0L, // Positive = You Will Get (Receivable), Negative = You Will Give (Payable)
    val totalGivenCents: Long = 0L,
    val totalGotCents: Long = 0L,
    val notes: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun categoryEnum(): PartyCategory = PartyCategory.fromRaw(category)
}

enum class TxType {
    GAVE, // Credit Given / Cash Out
    GOT;  // Payment Received / Cash In

    companion object {
        fun fromRaw(raw: String): TxType =
            entries.firstOrNull { it.name == raw } ?: GAVE
    }
}

@Entity(tableName = "ledger_transactions")
data class LedgerTransaction(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val partyId: String? = null,
    val partyName: String? = null,
    val txType: String = TxType.GAVE.name,
    val amountCents: Long = 0L,
    val category: String = "General",
    val note: String? = null,
    val txDateEpochMs: Long = System.currentTimeMillis(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun txTypeEnum(): TxType = TxType.fromRaw(txType)
}

enum class ScheduleDirection {
    PAYABLE,
    RECEIVABLE;

    companion object {
        fun fromRaw(raw: String): ScheduleDirection =
            entries.firstOrNull { it.name == raw } ?: PAYABLE
    }
}

@Entity(tableName = "payment_schedules")
data class PaymentSchedule(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val partyId: String? = null,
    val partyName: String? = null,
    val amountCents: Long = 0L,
    val direction: String = ScheduleDirection.PAYABLE.name,
    val frequency: String = ScheduleFrequency.MONTHLY.name,
    val customIntervalDays: Long = 30L,
    val startDateIso: String = "",
    val nextDueDateIso: String = "",
    val totalInstallments: Long = 0L,
    val paidInstallments: Long = 0L,
    val active: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun directionEnum(): ScheduleDirection = ScheduleDirection.fromRaw(direction)
    fun frequencyEnum(): ScheduleFrequency =
        ScheduleFrequency.entries.firstOrNull { it.name == frequency } ?: ScheduleFrequency.MONTHLY
}

data class SyncSnapshot<T>(
    val items: List<T> = emptyList(),
    val hasPendingWrites: Boolean = false,
    val isFromCache: Boolean = true,
    val pendingIds: Set<String> = emptySet()
)

object CurrencyFormatter {
    val SUPPORTED_CURRENCIES = listOf("₹", "$", "€", "£")

    fun formatCents(cents: Long, symbol: String = "₹", includeSign: Boolean = false): String {
        val sign = when {
            cents < 0 -> "-"
            includeSign && cents > 0 -> "+"
            else -> ""
        }
        val absCents = abs(cents)
        val whole = absCents / 100L
        val frac = (absCents % 100L).toInt()
        val locale = if (symbol == "₹") Locale("en", "IN") else Locale.US
        val wholeFormatted = NumberFormat.getIntegerInstance(locale).format(whole)
        return if (frac == 0) {
            "$sign$symbol$wholeFormatted"
        } else {
            String.format(Locale.US, "%s%s%s.%02d", sign, symbol, wholeFormatted, frac)
        }
    }

    fun parseAmountToCents(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd <= BigDecimal.ZERO) return null
            val centsBd = bd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP)
            val cents = centsBd.longValueExact()
            if (cents <= 0L || cents > 100_000_000_000L) null else cents
        } catch (_: Exception) {
            null
        }
    }
}
