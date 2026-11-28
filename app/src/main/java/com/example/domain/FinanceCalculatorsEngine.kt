package com.example.domain

import kotlin.math.pow

data class GstResult(
    val baseAmount: Double,
    val gstAmount: Double,
    val cgstAmount: Double,
    val sgstAmount: Double,
    val totalAmount: Double
)

data class DiscountResult(
    val originalPrice: Double,
    val discountPercent: Double,
    val savedAmount: Double,
    val finalPrice: Double
)

data class ProfitResult(
    val costPrice: Double,
    val sellingPrice: Double,
    val profitOrLossAmount: Double,
    val isProfit: Boolean,
    val profitPercent: Double,
    val marginPercent: Double
)

data class EmiResult(
    val principal: Double,
    val monthlyEmi: Double,
    val totalInterest: Double,
    val totalPayment: Double
)

data class InvestmentResult(
    val investedAmount: Double,
    val estimatedReturns: Double,
    val maturityAmount: Double
)

data class BillSplitResult(
    val billAmount: Double,
    val tipAmount: Double,
    val grandTotal: Double,
    val perPersonAmount: Double,
    val peopleCount: Int
)

object FinanceCalculatorsEngine {

    fun calculateGst(amount: Double, gstPercent: Double, addGst: Boolean): GstResult {
        if (amount <= 0.0 || gstPercent < 0.0) return GstResult(0.0, 0.0, 0.0, 0.0, 0.0)
        val rate = gstPercent / 100.0
        val base: Double
        val total: Double
        if (addGst) {
            base = amount
            total = amount * (1.0 + rate)
        } else {
            total = amount
            base = amount / (1.0 + rate)
        }
        val gst = total - base
        return GstResult(
            baseAmount = base,
            gstAmount = gst,
            cgstAmount = gst / 2.0,
            sgstAmount = gst / 2.0,
            totalAmount = total
        )
    }

    fun calculateDiscount(originalPrice: Double, discountPercent: Double): DiscountResult {
        if (originalPrice <= 0.0) return DiscountResult(0.0, 0.0, 0.0, 0.0)
        val clampedPct = discountPercent.coerceIn(0.0, 100.0)
        val saved = originalPrice * (clampedPct / 100.0)
        return DiscountResult(
            originalPrice = originalPrice,
            discountPercent = clampedPct,
            savedAmount = saved,
            finalPrice = (originalPrice - saved).coerceAtLeast(0.0)
        )
    }

    fun calculateProfit(costPrice: Double, sellingPrice: Double): ProfitResult {
        if (costPrice <= 0.0) return ProfitResult(0.0, sellingPrice.coerceAtLeast(0.0), 0.0, true, 0.0, 0.0)
        val diff = sellingPrice - costPrice
        val pctOnCost = (diff / costPrice) * 100.0
        val marginOnSelling = if (sellingPrice > 0.0) (diff / sellingPrice) * 100.0 else 0.0
        return ProfitResult(
            costPrice = costPrice,
            sellingPrice = sellingPrice,
            profitOrLossAmount = diff,
            isProfit = diff >= 0.0,
            profitPercent = pctOnCost,
            marginPercent = marginOnSelling
        )
    }

    fun calculateEmi(principal: Double, annualRatePercent: Double, tenureMonths: Int): EmiResult {
        if (principal <= 0.0 || tenureMonths <= 0) return EmiResult(0.0, 0.0, 0.0, 0.0)
        val monthlyRate = (annualRatePercent / 12.0) / 100.0
        val emi = if (monthlyRate == 0.0) {
            principal / tenureMonths
        } else {
            val factor = (1.0 + monthlyRate).pow(tenureMonths)
            (principal * monthlyRate * factor) / (factor - 1.0)
        }
        val total = emi * tenureMonths
        return EmiResult(
            principal = principal,
            monthlyEmi = emi,
            totalInterest = (total - principal).coerceAtLeast(0.0),
            totalPayment = total
        )
    }

    fun calculateSip(monthlyInvestment: Double, annualRatePercent: Double, years: Int): InvestmentResult {
        if (monthlyInvestment <= 0.0 || years <= 0) return InvestmentResult(0.0, 0.0, 0.0)
        val months = years * 12
        val invested = monthlyInvestment * months
        val i = (annualRatePercent / 12.0) / 100.0
        val maturity = if (i == 0.0) {
            invested
        } else {
            monthlyInvestment * (((1.0 + i).pow(months) - 1.0) / i) * (1.0 + i)
        }
        return InvestmentResult(
            investedAmount = invested,
            estimatedReturns = (maturity - invested).coerceAtLeast(0.0),
            maturityAmount = maturity
        )
    }

    fun calculateFd(principal: Double, annualRatePercent: Double, years: Double): InvestmentResult {
        if (principal <= 0.0 || years <= 0.0) return InvestmentResult(0.0, 0.0, 0.0)
        val r = annualRatePercent / 100.0
        // Standard quarterly compounding for FD
        val n = 4.0
        val maturity = principal * (1.0 + r / n).pow(n * years)
        return InvestmentResult(
            investedAmount = principal,
            estimatedReturns = (maturity - principal).coerceAtLeast(0.0),
            maturityAmount = maturity
        )
    }

    fun calculateBillSplit(billAmount: Double, tipPercent: Double, peopleCount: Int): BillSplitResult {
        val safePeople = peopleCount.coerceAtLeast(1)
        if (billAmount <= 0.0) return BillSplitResult(0.0, 0.0, 0.0, 0.0, safePeople)
        val tip = billAmount * (tipPercent.coerceAtLeast(0.0) / 100.0)
        val grand = billAmount + tip
        return BillSplitResult(
            billAmount = billAmount,
            tipAmount = tip,
            grandTotal = grand,
            perPersonAmount = grand / safePeople,
            peopleCount = safePeople
        )
    }
}
