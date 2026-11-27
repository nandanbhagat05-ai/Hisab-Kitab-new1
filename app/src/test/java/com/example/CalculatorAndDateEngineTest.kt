package com.example

import com.example.data.CurrencyFormatter
import com.example.domain.AngleMode
import com.example.domain.CalendarDate
import com.example.domain.CashDenominationEngine
import com.example.domain.DateAndAgeEngine
import com.example.domain.EvalResult
import com.example.domain.ScheduleFrequency
import com.example.domain.ScientificCalculatorEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorAndDateEngineTest {

    @Test
    fun scientificCalculator_evaluatesPrecedenceAndTrigInDegAndRad() {
        val arith = ScientificCalculatorEngine.evaluate("2 + 3 × 4^2 − 10 ÷ 2", AngleMode.DEG)
        assertTrue(arith is EvalResult.Success)
        assertEquals("45", (arith as EvalResult.Success).formatted)

        val trigDeg = ScientificCalculatorEngine.evaluate("sin(30) + cos(60)", AngleMode.DEG)
        assertTrue(trigDeg is EvalResult.Success)
        assertEquals("1", (trigDeg as EvalResult.Success).formatted)

        val trigRad = ScientificCalculatorEngine.evaluate("cos(π)", AngleMode.RAD)
        assertTrue(trigRad is EvalResult.Success)
        assertEquals("-1", (trigRad as EvalResult.Success).formatted)

        val logFact = ScientificCalculatorEngine.evaluate("log(100) + 5!", AngleMode.DEG)
        assertTrue(logFact is EvalResult.Success)
        assertEquals("122", (logFact as EvalResult.Success).formatted)

        val implicitMul = ScientificCalculatorEngine.evaluate("2(3+4) + √(16)", AngleMode.DEG)
        assertTrue(implicitMul is EvalResult.Success)
        assertEquals("18", (implicitMul as EvalResult.Success).formatted)

        val divZero = ScientificCalculatorEngine.evaluate("10÷0", AngleMode.DEG)
        assertTrue(divZero is EvalResult.Error)
    }

    @Test
    fun dateAndAgeEngine_handlesLeapYearsOffsetsAndRecurringSchedules() {
        val dob = CalendarDate(2000, 2, 29)
        val asOf = CalendarDate(2026, 11, 27)
        val age = DateAndAgeEngine.calculateAge(dob, asOf)
        assertNotNull(age)
        assertEquals(26, age!!.years)
        assertEquals(8, age.months)
        assertEquals(29, age.days)

        // Invalid future DOB
        assertNull(DateAndAgeEngine.calculateAge(CalendarDate(2030, 1, 1), asOf))

        // Month-end clamping: Jan 31 + 1 month -> Feb 28 (non-leap) or Feb 29 (leap)
        assertEquals(
            CalendarDate(2026, 2, 28),
            DateAndAgeEngine.addMonths(CalendarDate(2026, 1, 31), 1)
        )
        assertEquals(
            CalendarDate(2024, 2, 29),
            DateAndAgeEngine.addMonths(CalendarDate(2024, 1, 31), 1)
        )

        // Recurring schedule generation
        val schedule = DateAndAgeEngine.generateRecurringSchedule(
            startDate = CalendarDate(2026, 1, 31),
            frequency = ScheduleFrequency.MONTHLY,
            customIntervalDays = 30,
            count = 3
        )
        assertEquals(
            listOf(
                CalendarDate(2026, 1, 31),
                CalendarDate(2026, 2, 28),
                CalendarDate(2026, 3, 31)
            ),
            schedule
        )
    }

    @Test
    fun currencyFormatter_parsesAndFormatsCentsAccurately() {
        assertEquals(15050L, CurrencyFormatter.parseAmountToCents("150.50"))
        assertEquals(100000L, CurrencyFormatter.parseAmountToCents("1,000"))
        assertNull(CurrencyFormatter.parseAmountToCents("0"))
        assertNull(CurrencyFormatter.parseAmountToCents("-50"))
        assertEquals("₹1,500", CurrencyFormatter.formatCents(150000L, "₹"))
        assertEquals("-₹250.75", CurrencyFormatter.formatCents(-25075L, "₹"))
    }

    @Test
    fun cashDenominationEngine_calculatesTotalsWordsAndTargetDiff() {
        val counts = mapOf(
            50000L to 4,  // ₹2,000
            20000L to 3,  // ₹600
            10000L to 2,  // ₹200
            500L to 5     // ₹25
        )
        val summary = CashDenominationEngine.calculateSummary(
            currencySymbol = "₹",
            counts = counts,
            targetRaw = "3000"
        )
        assertEquals(282500L, summary.totalCents)
        assertEquals(14, summary.totalPieces)
        assertEquals("Two Thousand Eight Hundred Twenty Five Rupees", summary.amountInWords)
        assertEquals(-17500L, summary.differenceCents)
        assertEquals("2825", CashDenominationEngine.centsToPlainDecimal(summary.totalCents))

        val lakhWords = CashDenominationEngine.formatAmountInWords(12500000L, "₹")
        assertEquals("One Lakh Twenty Five Thousand Rupees", lakhWords)

        val usdWords = CashDenominationEngine.formatAmountInWords(125025L, "$")
        assertEquals("One Thousand Two Hundred Fifty Dollars and Twenty Five Cents", usdWords)
    }
}
