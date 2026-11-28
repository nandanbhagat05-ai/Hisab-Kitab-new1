package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.FinanceCalculatorsEngine
import com.example.domain.ScientificCalculatorEngine
import com.example.share.ReceiptExportEngine
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PayableRose
import com.example.ui.theme.ReceivableEmerald
import java.util.Locale
import kotlin.math.abs

private fun fmtMoney(amount: Double, symbol: String): String {
    val clean = if (abs(amount) < 0.005) 0.0 else amount
    return "$symbol${String.format(Locale.US, "%,.2f", clean)}"
}

private fun sanitizeDecimal(raw: String): String {
    val filtered = raw.filter { it.isDigit() || it == '.' }
    val firstDot = filtered.indexOf('.')
    if (firstDot == -1) return filtered.take(12)
    val before = filtered.substring(0, firstDot + 1)
    val after = filtered.substring(firstDot + 1).replace(".", "")
    return (before + after).take(14)
}

@Composable
fun GstCalculatorPane(
    currencySymbol: String,
    onSendToLedger: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val s = LocalAppStrings.current
    var amountText by remember { mutableStateOf("1000") }
    var gstRateText by remember { mutableStateOf("18") }
    var addGst by remember { mutableStateOf(true) }

    val amount = amountText.toDoubleOrNull() ?: 0.0
    val rate = gstRateText.toDoubleOrNull() ?: 0.0
    val result = remember(amount, rate, addGst) {
        FinanceCalculatorsEngine.calculateGst(amount, rate, addGst)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.ReceiptLong, null, tint = MaterialTheme.colorScheme.primary)
                    Text(s.gstTitle, style = MaterialTheme.typography.titleMedium)
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = addGst,
                        onClick = { addGst = true },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("gst_add_mode")
                    ) { Text(s.addGst) }
                    SegmentedButton(
                        selected = !addGst,
                        onClick = { addGst = false },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("gst_remove_mode")
                    ) { Text(s.removeGst) }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = sanitizeDecimal(it) },
                    label = { Text(if (addGst) "${s.origAmountLabel} ($currencySymbol)" else "${s.inclGstLabel} ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("gst_amount_input")
                )

                Text(s.selectGstSlab, style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("3", "5", "12", "18", "28").forEach { slab ->
                        FilterChip(
                            selected = gstRateText == slab,
                            onClick = { gstRateText = slab },
                            label = { Text("$slab%") }
                        )
                    }
                }

                OutlinedTextField(
                    value = gstRateText,
                    onValueChange = { gstRateText = sanitizeDecimal(it) },
                    label = { Text(s.customGstLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FinanceBreakdownRow(s.basePriceExcl, fmtMoney(result.baseAmount, currencySymbol))
                        FinanceBreakdownRow("CGST (${ScientificCalculatorEngine.formatResult(rate / 2.0)}%)", fmtMoney(result.cgstAmount, currencySymbol))
                        FinanceBreakdownRow("SGST (${ScientificCalculatorEngine.formatResult(rate / 2.0)}%)", fmtMoney(result.sgstAmount, currencySymbol))
                        FinanceBreakdownRow(s.totalGst, fmtMoney(result.gstAmount, currencySymbol))
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        FinanceBreakdownRow(
                            s.finalTotal,
                            fmtMoney(result.totalAmount, currencySymbol),
                            emphasize = true
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            val summary = "*AtharvNandan • GST Bill*\n" +
                                "Base: ${fmtMoney(result.baseAmount, currencySymbol)}\n" +
                                "GST (${gstRateText}%): ${fmtMoney(result.gstAmount, currencySymbol)}\n" +
                                "CGST + SGST: ${fmtMoney(result.cgstAmount, currencySymbol)} + ${fmtMoney(result.sgstAmount, currencySymbol)}\n" +
                                "Total: ${fmtMoney(result.totalAmount, currencySymbol)}"
                            ReceiptExportEngine.sharePlainTextToWhatsApp(context, summary)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(s.whatsapp)
                    }
                    if (result.totalAmount > 0.0) {
                        Button(
                            onClick = {
                                onSendToLedger(String.format(Locale.US, "%.2f", result.totalAmount))
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.AccountBalanceWallet, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(s.addToKhata)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun DiscountAndProfitPane(
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var mrpText by remember { mutableStateOf("1500") }
    var discPctText by remember { mutableStateOf("15") }

    var costText by remember { mutableStateOf("800") }
    var sellText by remember { mutableStateOf("1000") }

    val discResult = remember(mrpText, discPctText) {
        FinanceCalculatorsEngine.calculateDiscount(
            mrpText.toDoubleOrNull() ?: 0.0,
            discPctText.toDoubleOrNull() ?: 0.0
        )
    }
    val profitResult = remember(costText, sellText) {
        FinanceCalculatorsEngine.calculateProfit(
            costText.toDoubleOrNull() ?: 0.0,
            sellText.toDoubleOrNull() ?: 0.0
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Discount Calculator Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Percent, null, tint = MaterialTheme.colorScheme.primary)
                    Text(s.discountTitle, style = MaterialTheme.typography.titleMedium)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = mrpText,
                        onValueChange = { mrpText = sanitizeDecimal(it) },
                        label = { Text("${s.mrpLabel} ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.2f).testTag("discount_mrp_input")
                    )
                    OutlinedTextField(
                        value = discPctText,
                        onValueChange = { discPctText = sanitizeDecimal(it) },
                        label = { Text(s.discountPctLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("discount_pct_input")
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("5", "10", "15", "20", "25", "50").forEach { pct ->
                        FilterChip(
                            selected = discPctText == pct,
                            onClick = { discPctText = pct },
                            label = { Text("$pct${s.offSuffix}") }
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FinanceBreakdownRow(s.youSave, fmtMoney(discResult.savedAmount, currencySymbol))
                        FinanceBreakdownRow(s.payablePrice, fmtMoney(discResult.finalPrice, currencySymbol), emphasize = true)
                    }
                }
            }
        }

        // Profit & Margin Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Storefront, null, tint = MaterialTheme.colorScheme.primary)
                    Text(s.profitTitle, style = MaterialTheme.typography.titleMedium)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = sanitizeDecimal(it) },
                        label = { Text("${s.buyCostLabel} ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("profit_cost_input")
                    )
                    OutlinedTextField(
                        value = sellText,
                        onValueChange = { sellText = sanitizeDecimal(it) },
                        label = { Text("${s.sellPriceLabel} ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("profit_sell_input")
                    )
                }

                val tint = if (profitResult.isProfit) ReceivableEmerald else PayableRose
                Surface(
                    color = tint.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FinanceBreakdownRow(
                            if (profitResult.isProfit) s.netProfit else s.netLoss,
                            fmtMoney(abs(profitResult.profitOrLossAmount), currencySymbol),
                            emphasize = true
                        )
                        FinanceBreakdownRow(
                            s.markupOnCost,
                            "${String.format(Locale.US, "%.2f", profitResult.profitPercent)}%"
                        )
                        FinanceBreakdownRow(
                            s.marginOnSelling,
                            "${String.format(Locale.US, "%.2f", profitResult.marginPercent)}%"
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun EmiSipFdPane(
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var mode by remember { mutableIntStateOf(0) } // 0=EMI, 1=SIP, 2=FD
    var amountText by remember { mutableStateOf("500000") }
    var rateText by remember { mutableStateOf("9.5") }
    var durationText by remember { mutableStateOf("36") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Savings, null, tint = MaterialTheme.colorScheme.primary)
                    Text(s.emiTitle, style = MaterialTheme.typography.titleMedium)
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf(s.loanEmi, s.sip, s.fixedDeposit).forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = mode == idx,
                            onClick = {
                                mode = idx
                                when (idx) {
                                    0 -> { amountText = "500000"; rateText = "9.5"; durationText = "36" }
                                    1 -> { amountText = "5000"; rateText = "12"; durationText = "10" }
                                    2 -> { amountText = "100000"; rateText = "7.2"; durationText = "5" }
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(idx, 3)
                        ) { Text(label) }
                    }
                }

                val principal = amountText.toDoubleOrNull() ?: 0.0
                val rate = rateText.toDoubleOrNull() ?: 0.0
                val durNum = durationText.toDoubleOrNull() ?: 0.0

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = sanitizeDecimal(it) },
                    label = {
                        Text(
                            when (mode) {
                                0 -> "${s.loanAmountLabel} ($currencySymbol)"
                                1 -> "${s.monthlySipLabel} ($currencySymbol)"
                                else -> "${s.fdDepositLabel} ($currencySymbol)"
                            }
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = sanitizeDecimal(it) },
                        label = { Text(s.interestRateLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = sanitizeDecimal(it) },
                        label = { Text(if (mode == 0) s.tenureMonthsLabel else s.durationYearsLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        when (mode) {
                            0 -> {
                                val emi = FinanceCalculatorsEngine.calculateEmi(principal, rate, durNum.toInt())
                                FinanceBreakdownRow(s.monthlyEmi, fmtMoney(emi.monthlyEmi, currencySymbol), emphasize = true)
                                FinanceBreakdownRow(s.principalLoan, fmtMoney(emi.principal, currencySymbol))
                                FinanceBreakdownRow(s.totalInterest, fmtMoney(emi.totalInterest, currencySymbol))
                                FinanceBreakdownRow(s.totalPayable, fmtMoney(emi.totalPayment, currencySymbol))
                            }
                            1 -> {
                                val sip = FinanceCalculatorsEngine.calculateSip(principal, rate, durNum.toInt())
                                FinanceBreakdownRow(s.investedTotal, fmtMoney(sip.investedAmount, currencySymbol))
                                FinanceBreakdownRow(s.estWealthGain, fmtMoney(sip.estimatedReturns, currencySymbol))
                                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                FinanceBreakdownRow(s.maturityValue, fmtMoney(sip.maturityAmount, currencySymbol), emphasize = true)
                            }
                            else -> {
                                val fd = FinanceCalculatorsEngine.calculateFd(principal, rate, durNum)
                                FinanceBreakdownRow(s.depositAmount, fmtMoney(fd.investedAmount, currencySymbol))
                                FinanceBreakdownRow(s.interestEarned, fmtMoney(fd.estimatedReturns, currencySymbol))
                                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                FinanceBreakdownRow(s.fdMaturityValue, fmtMoney(fd.maturityAmount, currencySymbol), emphasize = true)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun SplitBillPane(
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val s = LocalAppStrings.current
    var billText by remember { mutableStateOf("2400") }
    var tipText by remember { mutableStateOf("10") }
    var peopleCount by remember { mutableIntStateOf(4) }

    val result = remember(billText, tipText, peopleCount) {
        FinanceCalculatorsEngine.calculateBillSplit(
            billAmount = billText.toDoubleOrNull() ?: 0.0,
            tipPercent = tipText.toDoubleOrNull() ?: 0.0,
            peopleCount = peopleCount
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(s.splitBillTitle, style = MaterialTheme.typography.titleMedium)

                OutlinedTextField(
                    value = billText,
                    onValueChange = { billText = sanitizeDecimal(it) },
                    label = { Text("${s.totalBillLabel} ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("split_bill_amount")
                )

                Text(s.tipPctLabel, style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("0", "5", "10", "15", "20").forEach { tip ->
                        FilterChip(
                            selected = tipText == tip,
                            onClick = { tipText = tip },
                            label = { Text("$tip%") }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.numberOfPeople, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { if (peopleCount > 1) peopleCount-- },
                            modifier = Modifier.height(48.dp)
                        ) { Text("−", style = MaterialTheme.typography.titleMedium) }
                        Text(
                            text = "$peopleCount",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(
                            onClick = { if (peopleCount < 99) peopleCount++ },
                            modifier = Modifier.height(48.dp)
                        ) { Text("+", style = MaterialTheme.typography.titleMedium) }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FinanceBreakdownRow(s.baseBill, fmtMoney(result.billAmount, currencySymbol))
                        FinanceBreakdownRow("${s.tipLabel} (${tipText.ifBlank { "0" }}%)", fmtMoney(result.tipAmount, currencySymbol))
                        FinanceBreakdownRow(s.grandTotal, fmtMoney(result.grandTotal, currencySymbol))
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        FinanceBreakdownRow(
                            "${s.eachPersonPays} ($peopleCount)",
                            fmtMoney(result.perPersonAmount, currencySymbol),
                            emphasize = true
                        )
                    }
                }

                Button(
                    onClick = {
                        val msg = "*Split Bill • HisabCalc*\n" +
                            "Bill: ${fmtMoney(result.billAmount, currencySymbol)} + Tip: ${fmtMoney(result.tipAmount, currencySymbol)}\n" +
                            "Total: ${fmtMoney(result.grandTotal, currencySymbol)}\n" +
                            "Split among $peopleCount people: *${fmtMoney(result.perPersonAmount, currencySymbol)} per person*"
                        ReceiptExportEngine.sharePlainTextToWhatsApp(context, msg)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(s.shareSplitWhatsapp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun FinanceBreakdownRow(label: String, value: String, emphasize: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (emphasize) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = value,
            style = if (emphasize) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = if (emphasize) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
