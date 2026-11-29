package com.example.domain

import com.example.data.CurrencyFormatter

data class CashDenomination(
    val cents: Long,
    val label: String,
    val isCoin: Boolean = false
)

data class CashTallyRow(
    val denomination: CashDenomination,
    val count: Int,
    val subtotalCents: Long
)

data class CashTallySummary(
    val rows: List<CashTallyRow>,
    val notesTotalCents: Long = 0L,
    val otherPlusCents: Long = 0L,
    val otherMinusCents: Long = 0L,
    val totalCents: Long,
    val totalPieces: Int,
    val amountInWords: String,
    val targetCents: Long?,
    val differenceCents: Long?
)

object CashDenominationEngine {

    fun denominationsForCurrency(symbol: String): List<CashDenomination> = when (symbol) {
        "$" -> listOf(
            CashDenomination(10000L, "$100"),
            CashDenomination(5000L, "$50"),
            CashDenomination(2000L, "$20"),
            CashDenomination(1000L, "$10"),
            CashDenomination(500L, "$5"),
            CashDenomination(200L, "$2"),
            CashDenomination(100L, "$1"),
            CashDenomination(25L, "25¢", isCoin = true),
            CashDenomination(10L, "10¢", isCoin = true),
            CashDenomination(5L, "5¢", isCoin = true),
            CashDenomination(1L, "1¢", isCoin = true)
        )
        "€" -> listOf(
            CashDenomination(50000L, "€500"),
            CashDenomination(20000L, "€200"),
            CashDenomination(10000L, "€100"),
            CashDenomination(5000L, "€50"),
            CashDenomination(2000L, "€20"),
            CashDenomination(1000L, "€10"),
            CashDenomination(500L, "€5"),
            CashDenomination(200L, "€2", isCoin = true),
            CashDenomination(100L, "€1", isCoin = true),
            CashDenomination(50L, "50c", isCoin = true),
            CashDenomination(20L, "20c", isCoin = true),
            CashDenomination(10L, "10c", isCoin = true)
        )
        "£" -> listOf(
            CashDenomination(5000L, "£50"),
            CashDenomination(2000L, "£20"),
            CashDenomination(1000L, "£10"),
            CashDenomination(500L, "£5"),
            CashDenomination(200L, "£2", isCoin = true),
            CashDenomination(100L, "£1", isCoin = true),
            CashDenomination(50L, "50p", isCoin = true),
            CashDenomination(20L, "20p", isCoin = true),
            CashDenomination(10L, "10p", isCoin = true)
        )
        else -> listOf(
            CashDenomination(50000L, "₹500"),
            CashDenomination(20000L, "₹200"),
            CashDenomination(10000L, "₹100"),
            CashDenomination(5000L, "₹50"),
            CashDenomination(2000L, "₹20"),
            CashDenomination(1000L, "₹10"),
            CashDenomination(500L, "₹5", isCoin = true),
            CashDenomination(200L, "₹2", isCoin = true),
            CashDenomination(100L, "₹1", isCoin = true)
        )
    }

    fun calculateSummary(
        currencySymbol: String,
        counts: Map<Long, Int>,
        targetRaw: String = "",
        otherPlusRaw: String = "",
        otherMinusRaw: String = ""
    ): CashTallySummary {
        val denoms = denominationsForCurrency(currencySymbol)
        var notesTotalCents = 0L
        var totalPieces = 0

        val rows = denoms.map { denom ->
            val count = (counts[denom.cents] ?: 0).coerceIn(0, 999_999)
            val subtotal = denom.cents * count.toLong()
            notesTotalCents += subtotal
            totalPieces += count
            CashTallyRow(
                denomination = denom,
                count = count,
                subtotalCents = subtotal
            )
        }

        val otherPlusCents = CurrencyFormatter.parseAmountToCents(otherPlusRaw) ?: 0L
        val otherMinusCents = CurrencyFormatter.parseAmountToCents(otherMinusRaw) ?: 0L
        val netTotalCents = notesTotalCents + otherPlusCents - otherMinusCents

        val targetCents = CurrencyFormatter.parseAmountToCents(targetRaw)
        val diff = targetCents?.let { netTotalCents - it }

        return CashTallySummary(
            rows = rows,
            notesTotalCents = notesTotalCents,
            otherPlusCents = otherPlusCents,
            otherMinusCents = otherMinusCents,
            totalCents = netTotalCents,
            totalPieces = totalPieces,
            amountInWords = formatAmountInWords(netTotalCents, currencySymbol),
            targetCents = targetCents,
            differenceCents = diff
        )
    }

    fun formatShareableSummary(
        summary: CashTallySummary,
        currencySymbol: String
    ): String = buildString {
        appendLine("HisabCalc Cash Count")
        appendLine("--------------------")
        summary.rows.filter { it.count > 0 }.forEach { row ->
            appendLine(
                "${row.denomination.label} × ${row.count} = ${CurrencyFormatter.formatCents(row.subtotalCents, currencySymbol)}"
            )
        }
        if (summary.otherPlusCents > 0L) {
            appendLine("Online / Other (+): +${CurrencyFormatter.formatCents(summary.otherPlusCents, currencySymbol)}")
        }
        if (summary.otherMinusCents > 0L) {
            appendLine("Other (-): -${CurrencyFormatter.formatCents(summary.otherMinusCents, currencySymbol)}")
        }
        appendLine("--------------------")
        appendLine("Total Pieces: ${summary.totalPieces}")
        appendLine("Grand Total: ${CurrencyFormatter.formatCents(summary.totalCents, currencySymbol)}")
        append(summary.amountInWords)
    }

    fun formatLedgerNote(summary: CashTallySummary, currencySymbol: String): String {
        val parts = mutableListOf<String>()
        summary.rows.filter { it.count > 0 }.forEach { row ->
            parts.add("${row.denomination.label}×${row.count}")
        }
        if (summary.otherPlusCents > 0L) {
            parts.add("+${CurrencyFormatter.formatCents(summary.otherPlusCents, currencySymbol)}")
        }
        if (summary.otherMinusCents > 0L) {
            parts.add("-${CurrencyFormatter.formatCents(summary.otherMinusCents, currencySymbol)}")
        }
        return if (parts.isEmpty()) "Cash Counter Entry" else "Cash Count: ${parts.joinToString(", ")}"
    }

    fun centsToPlainDecimal(cents: Long): String {
        val absCents = kotlin.math.abs(cents)
        val whole = absCents / 100L
        val frac = (absCents % 100L).toInt()
        val sign = if (cents < 0L) "-" else ""
        return if (frac == 0) {
            "$sign$whole"
        } else {
            val trimmed = String.format(java.util.Locale.US, "%d.%02d", whole, frac)
            "$sign${trimmed.trimEnd('0').trimEnd('.')}"
        }
    }

    fun formatAmountInWords(cents: Long, currencySymbol: String): String {
        if (cents == 0L) return "Zero"
        if (cents < 0L) return "Minus ${formatAmountInWords(-cents, currencySymbol)}"
        val major = cents / 100L
        val minor = (cents % 100L).toInt()
        val useIndianSystem = currencySymbol == "₹"

        val (majorUnit, minorUnit) = when (currencySymbol) {
            "$" -> "Dollars" to "Cents"
            "€" -> "Euros" to "Cents"
            "£" -> "Pounds" to "Pence"
            else -> "Rupees" to "Paise"
        }

        val majorWords = if (major > 0L) {
            val w = if (useIndianSystem) numberToIndianWords(major) else numberToWesternWords(major)
            "$w $majorUnit"
        } else ""

        val minorWords = if (minor > 0) {
            val w = numberToWesternWords(minor.toLong())
            "$w $minorUnit"
        } else ""

        return when {
            majorWords.isNotEmpty() && minorWords.isNotEmpty() -> "$majorWords and $minorWords"
            majorWords.isNotEmpty() -> majorWords
            else -> minorWords
        }
    }

    private val ONES = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
        "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
        "Seventeen", "Eighteen", "Nineteen"
    )

    private val TENS = arrayOf(
        "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    )

    private fun twoDigits(n: Int): String = when {
        n == 0 -> ""
        n < 20 -> ONES[n]
        else -> {
            val t = TENS[n / 10]
            val o = ONES[n % 10]
            if (o.isEmpty()) t else "$t $o"
        }
    }

    private fun threeDigits(n: Int): String {
        val h = n / 100
        val rem = n % 100
        val hPart = if (h > 0) "${ONES[h]} Hundred" else ""
        val rPart = twoDigits(rem)
        return listOf(hPart, rPart).filter { it.isNotEmpty() }.joinToString(" ")
    }

    private fun numberToIndianWords(num: Long): String {
        if (num == 0L) return "Zero"
        var n = num
        val parts = mutableListOf<String>()

        val crores = (n / 10_000_000L).toInt()
        n %= 10_000_000L
        if (crores > 0) parts.add("${numberToIndianWords(crores.toLong())} Crore")

        val lakhs = (n / 100_000L).toInt()
        n %= 100_000L
        if (lakhs > 0) parts.add("${twoDigits(lakhs)} Lakh")

        val thousands = (n / 1_000L).toInt()
        n %= 1_000L
        if (thousands > 0) parts.add("${twoDigits(thousands)} Thousand")

        val rest = n.toInt()
        if (rest > 0) parts.add(threeDigits(rest))

        return parts.joinToString(" ")
    }

    private fun numberToWesternWords(num: Long): String {
        if (num == 0L) return "Zero"
        var n = num
        val parts = mutableListOf<String>()

        val billions = (n / 1_000_000_000L).toInt()
        n %= 1_000_000_000L
        if (billions > 0) parts.add("${threeDigits(billions)} Billion")

        val millions = (n / 1_000_000L).toInt()
        n %= 1_000_000L
        if (millions > 0) parts.add("${threeDigits(millions)} Million")

        val thousands = (n / 1_000L).toInt()
        n %= 1_000L
        if (thousands > 0) parts.add("${threeDigits(thousands)} Thousand")

        val rest = n.toInt()
        if (rest > 0) parts.add(threeDigits(rest))

        return parts.joinToString(" ")
    }
}
