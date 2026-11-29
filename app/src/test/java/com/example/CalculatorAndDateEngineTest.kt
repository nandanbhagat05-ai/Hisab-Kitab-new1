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

        val pctSub = ScientificCalculatorEngine.evaluate("500-30%", AngleMode.DEG)
        assertEquals("350", (pctSub as EvalResult.Success).formatted)

        val pctAdd = ScientificCalculatorEngine.evaluate("500+18%", AngleMode.DEG)
        assertEquals("590", (pctAdd as EvalResult.Success).formatted)

        val pctChain = ScientificCalculatorEngine.evaluate("1000+10%-5%", AngleMode.DEG)
        assertEquals("1045", (pctChain as EvalResult.Success).formatted)

        val pctMul = ScientificCalculatorEngine.evaluate("500×30%", AngleMode.DEG)
        assertEquals("150", (pctMul as EvalResult.Success).formatted)

        val pctStandalone = ScientificCalculatorEngine.evaluate("30%", AngleMode.DEG)
        assertEquals("0.3", (pctStandalone as EvalResult.Success).formatted)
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

    @Test
    fun financeCalculators_computeGstDiscountProfitEmiSipFdAndSplitBill() {
        val gstAdd = com.example.domain.FinanceCalculatorsEngine.calculateGst(1000.0, 18.0, addGst = true)
        assertEquals(180.0, gstAdd.gstAmount, 0.01)
        assertEquals(90.0, gstAdd.cgstAmount, 0.01)
        assertEquals(1180.0, gstAdd.totalAmount, 0.01)

        val gstRem = com.example.domain.FinanceCalculatorsEngine.calculateGst(1180.0, 18.0, addGst = false)
        assertEquals(1000.0, gstRem.baseAmount, 0.01)
        assertEquals(180.0, gstRem.gstAmount, 0.01)

        val disc = com.example.domain.FinanceCalculatorsEngine.calculateDiscount(1200.0, 10.0)
        assertEquals(120.0, disc.savedAmount, 0.01)
        assertEquals(1080.0, disc.finalPrice, 0.01)

        val profit = com.example.domain.FinanceCalculatorsEngine.calculateProfit(800.0, 1000.0)
        assertTrue(profit.isProfit)
        assertEquals(200.0, profit.profitOrLossAmount, 0.01)
        assertEquals(25.0, profit.profitPercent, 0.01)
        assertEquals(20.0, profit.marginPercent, 0.01)

        val emi = com.example.domain.FinanceCalculatorsEngine.calculateEmi(100000.0, 12.0, 12)
        assertEquals(8884.88, emi.monthlyEmi, 0.5)

        val sip = com.example.domain.FinanceCalculatorsEngine.calculateSip(5000.0, 12.0, 1)
        assertEquals(60000.0, sip.investedAmount, 0.01)
        assertTrue(sip.maturityAmount > 63000.0)

        val fd = com.example.domain.FinanceCalculatorsEngine.calculateFd(100000.0, 8.0, 1.0)
        assertEquals(108243.22, fd.maturityAmount, 0.5)

        val split = com.example.domain.FinanceCalculatorsEngine.calculateBillSplit(1000.0, 10.0, 4)
        assertEquals(1100.0, split.grandTotal, 0.01)
        assertEquals(275.0, split.perPersonAmount, 0.01)
    }

    @Test
    fun studentToolsAndVoiceParser_solveEquationsUnitsAndHinglishMath() {
        val lin = com.example.domain.StudentToolsEngine.solveLinearEquation("2x + 5 = 15")
        assertEquals("x = 5", lin.answerSummary)

        val linParens = com.example.domain.StudentToolsEngine.solveLinearEquation("3(x - 2) = 12")
        assertEquals("x = 6", linParens.answerSummary)

        val quad = com.example.domain.StudentToolsEngine.solveQuadratic(1.0, -5.0, 6.0)
        assertTrue(quad.answerSummary.contains("3") && quad.answerSummary.contains("2"))

        val tempF = com.example.domain.StudentToolsEngine.convertUnit(
            100.0,
            com.example.domain.StudentToolsEngine.TEMP_UNITS[0],
            com.example.domain.StudentToolsEngine.TEMP_UNITS[1]
        )
        assertEquals(212.0, tempF, 0.01)

        val voiceDisc = com.example.domain.VoiceMathParser.parseAndEvaluate("1200 ka 10% discount")
        assertEquals("1080", voiceDisc.answerText)

        val voiceGst = com.example.domain.VoiceMathParser.parseAndEvaluate("500 me 18% gst jodo")
        assertEquals("590", voiceGst.answerText)

        val voiceMul = com.example.domain.VoiceMathParser.parseAndEvaluate("250 guna 4")
        assertEquals("1000", voiceMul.answerText)

        val usdToInr = com.example.data.CurrencyRateService.convert(
            10.0, "USD", "INR", com.example.data.CurrencyRateService.BASELINE_USD_RATES
        )
        assertEquals(844.0, usdToInr, 0.01)
    }

    @Test
    fun cashCountExcludes2000Note_andAllLanguagesLoadProperly() {
        val inrDenoms = CashDenominationEngine.denominationsForCurrency("₹")
        assertTrue(inrDenoms.none { it.cents == 200000L })
        assertEquals(50000L, inrDenoms.first().cents)

        com.example.ui.i18n.AppLanguage.entries.forEach { lang ->
            assertEquals(lang, com.example.ui.i18n.AppLanguage.fromCode(lang.code))
            val s = com.example.ui.i18n.stringsFor(lang)
            assertTrue(s.tabBasic.isNotBlank())
            assertTrue(s.tabFinance.isNotBlank())
            assertTrue(s.tabStudent.isNotBlank())
            assertTrue(s.tabDailyLife.isNotBlank())
            assertTrue(s.cashCounterTitle.isNotBlank())
        }
    }

    @Test
    fun cashCountSupportsOnlinePlusAndOtherMinus() {
        val counts = mapOf(50000L to 2) // ₹1,000
        val summary = CashDenominationEngine.calculateSummary(
            currencySymbol = "₹",
            counts = counts,
            targetRaw = "1200",
            otherPlusRaw = "350",
            otherMinusRaw = "150"
        )
        assertEquals(100000L, summary.notesTotalCents)
        assertEquals(35000L, summary.otherPlusCents)
        assertEquals(15000L, summary.otherMinusCents)
        assertEquals(120000L, summary.totalCents)
        assertEquals(0L, summary.differenceCents)
        assertEquals("One Thousand Two Hundred Rupees", summary.amountInWords)
    }
}
